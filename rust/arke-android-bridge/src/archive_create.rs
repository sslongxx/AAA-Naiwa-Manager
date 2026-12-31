//! 创建压缩包：支持 ZIP（可 AES-256 加密）、7z、tar、tar.gz、tar.xz、tar.bz2，
//! 以及把 ZIP / 7z 按固定字节切成 `.001`、`.002`… 分卷（与读取侧 `arke-core` 的分卷规则一致）。
//!
//! 只处理本机路径（Kotlin 侧负责选择本机源与目标目录、生成唯一文件名、复制/撤销）；
//! 先写到目标目录的隐藏临时文件，成功后原子改名或切分，失败/取消会清理临时文件与半成品分卷。

use std::collections::HashSet;
use std::fs::{self, File, OpenOptions};
use std::io::{self, BufWriter, Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::OnceLock;

use serde::Deserialize;
use serde_json::{Value, json};
use zip::write::SimpleFileOptions;
use zip::{AesMode, CompressionMethod, ZipWriter};

static CANCEL: AtomicBool = AtomicBool::new(false);
static BUSY: AtomicBool = AtomicBool::new(false);
static DONE: AtomicU64 = AtomicU64::new(0);
static TOTAL: AtomicU64 = AtomicU64::new(0);

#[derive(Deserialize)]
struct Request {
    sources: Vec<String>,
    #[serde(rename = "destDir")]
    dest_dir: String,
    name: String,
    format: String,
    #[serde(default)]
    password: String,
    #[serde(rename = "splitBytes", default)]
    split_bytes: u64,
}

struct Item {
    path: PathBuf,
    name: String,
    is_dir: bool,
    size: u64,
}

struct Failure {
    message: String,
    code: &'static str,
}

impl Failure {
    fn new(message: impl Into<String>, code: &'static str) -> Self {
        Self {
            message: message.into(),
            code,
        }
    }
}

fn failure(message: impl Into<String>, code: &'static str) -> String {
    json!({"ok": false, "error": message.into(), "code": code}).to_string()
}

fn cancelled() -> Failure {
    Failure::new("已取消压缩", "cancelled")
}

fn check_cancel() -> Result<(), Failure> {
    if CANCEL.load(Ordering::Relaxed) {
        Err(cancelled())
    } else {
        Ok(())
    }
}

/// 界面取消当前压缩（只在有任务运行时生效）。
pub(crate) fn cancel() {
    CANCEL.store(true, Ordering::SeqCst);
}

/// 当前进度（已处理原始字节 / 总字节），供 Kotlin 任务面板轮询。
pub(crate) fn progress_json() -> String {
    json!({
        "done": DONE.load(Ordering::Relaxed),
        "total": TOTAL.load(Ordering::Relaxed),
    })
    .to_string()
}

struct BusyGuard;

impl BusyGuard {
    fn acquire() -> Option<Self> {
        if BUSY.swap(true, Ordering::SeqCst) {
            None
        } else {
            CANCEL.store(false, Ordering::SeqCst);
            DONE.store(0, Ordering::Relaxed);
            TOTAL.store(0, Ordering::Relaxed);
            Some(Self)
        }
    }
}

impl Drop for BusyGuard {
    fn drop(&mut self) {
        BUSY.store(false, Ordering::SeqCst);
        CANCEL.store(false, Ordering::SeqCst);
    }
}

/// 可取消、带进度的复制。`reader` 读到 0 表示结束。
fn pump(reader: &mut impl Read, writer: &mut impl Write) -> io::Result<u64> {
    let mut buf = vec![0u8; 256 * 1024];
    let mut copied = 0u64;
    loop {
        if CANCEL.load(Ordering::Relaxed) {
            return Err(io::Error::new(io::ErrorKind::Interrupted, "cancelled"));
        }
        let n = reader.read(&mut buf)?;
        if n == 0 {
            break;
        }
        writer.write_all(&buf[..n])?;
        copied += n as u64;
        DONE.fetch_add(n as u64, Ordering::Relaxed);
    }
    Ok(copied)
}

/// 包装成可取消、计进度的读取器（给 7z 写入器用）。
struct ProgressReader<R> {
    inner: R,
}

impl<R: Read> Read for ProgressReader<R> {
    fn read(&mut self, buf: &mut [u8]) -> io::Result<usize> {
        if CANCEL.load(Ordering::Relaxed) {
            return Err(io::Error::new(io::ErrorKind::Interrupted, "cancelled"));
        }
        let n = self.inner.read(buf)?;
        if n > 0 {
            DONE.fetch_add(n as u64, Ordering::Relaxed);
        }
        Ok(n)
    }
}

fn is_cancel_error(err: &io::Error) -> bool {
    err.kind() == io::ErrorKind::Interrupted && CANCEL.load(Ordering::Relaxed)
}

fn collect_source(
    path: &Path,
    name: &str,
    out: &mut Vec<Item>,
    visited: &mut HashSet<PathBuf>,
) -> Result<(), Failure> {
    check_cancel()?;
    let meta = fs::symlink_metadata(path)
        .map_err(|err| Failure::new(format!("无法读取「{name}」：{err}"), "other"))?;
    if meta.file_type().is_symlink() {
        return Ok(());
    }
    if meta.is_dir() {
        let canonical = fs::canonicalize(path).unwrap_or_else(|_| path.to_path_buf());
        if !visited.insert(canonical) {
            return Ok(());
        }
        out.push(Item {
            path: path.to_path_buf(),
            name: name.to_string(),
            is_dir: true,
            size: 0,
        });
        let mut children: Vec<_> = fs::read_dir(path)
            .map_err(|err| Failure::new(format!("无法读取文件夹「{name}」：{err}"), "other"))?
            .filter_map(|entry| entry.ok())
            .collect();
        children.sort_by_key(|entry| entry.file_name());
        for child in children {
            let child_name = child.file_name().to_string_lossy().into_owned();
            collect_source(
                &child.path(),
                &format!("{name}/{child_name}"),
                out,
                visited,
            )?;
        }
    } else if meta.is_file() {
        out.push(Item {
            path: path.to_path_buf(),
            name: name.to_string(),
            is_dir: false,
            size: meta.len(),
        });
    }
    Ok(())
}

fn write_zip(items: &[Item], temp: &Path, password: &str) -> Result<(), Failure> {
    let file = File::create(temp)
        .map_err(|err| Failure::new(format!("无法创建压缩包：{err}"), "other"))?;
    let mut zip = ZipWriter::new(BufWriter::new(file));
    for item in items {
        check_cancel()?;
        if item.is_dir {
            let opts = SimpleFileOptions::default()
                .compression_method(CompressionMethod::Stored)
                .unix_permissions(0o755);
            let dir_name = format!("{}/", item.name.trim_end_matches('/'));
            zip.add_directory(dir_name, opts)
                .map_err(|err| Failure::new(format!("写入 zip 失败：{err}"), "other"))?;
            continue;
        }
        let mut input = File::open(&item.path)
            .map_err(|err| Failure::new(format!("无法读取「{}」：{err}", item.name), "other"))?;
        let base = SimpleFileOptions::default()
            .compression_method(CompressionMethod::Deflated)
            .unix_permissions(0o644);
        if password.is_empty() {
            zip.start_file(item.name.as_str(), base)
                .map_err(|err| Failure::new(format!("写入 zip 失败：{err}"), "other"))?;
        } else {
            let opts = base.with_aes_encryption(AesMode::Aes256, password);
            zip.start_file(item.name.as_str(), opts)
                .map_err(|err| Failure::new(format!("写入 zip 失败：{err}"), "other"))?;
        }
        pump(&mut input, &mut zip).map_err(|err| {
            if is_cancel_error(&err) {
                cancelled()
            } else {
                Failure::new(format!("写入 zip 失败：{err}"), "other")
            }
        })?;
    }
    let mut writer = zip
        .finish()
        .map_err(|err| Failure::new(format!("写入 zip 失败：{err}"), "other"))?;
    writer
        .flush()
        .map_err(|err| Failure::new(format!("写入 zip 失败：{err}"), "other"))?;
    Ok(())
}

fn write_tar_entries<W: Write>(builder: &mut tar::Builder<W>, items: &[Item]) -> Result<(), Failure> {
    for item in items {
        check_cancel()?;
        let mut header = tar::Header::new_gnu();
        header.set_mode(if item.is_dir { 0o755 } else { 0o644 });
        header.set_size(if item.is_dir { 0 } else { item.size });
        header.set_entry_type(if item.is_dir {
            tar::EntryType::Directory
        } else {
            tar::EntryType::Regular
        });
        if item.is_dir {
            let dir_name = format!("{}/", item.name.trim_end_matches('/'));
            builder
                .append_data(&mut header, &dir_name, io::empty())
                .map_err(|err| Failure::new(format!("写入 tar 失败：{err}"), "other"))?;
        } else {
            let mut input = File::open(&item.path)
                .map_err(|err| Failure::new(format!("无法读取「{}」：{err}", item.name), "other"))?;
            let mut counting = PumpReader {
                inner: &mut input,
            };
            builder
                .append_data(&mut header, &item.name, &mut counting)
                .map_err(|err| {
                    if is_cancel_error(&err) || CANCEL.load(Ordering::Relaxed) {
                        cancelled()
                    } else {
                        Failure::new(format!("写入 tar 失败：{err}"), "other")
                    }
                })?;
        }
    }
    Ok(())
}

struct PumpReader<'a, R: Read> {
    inner: &'a mut R,
}

impl<R: Read> Read for PumpReader<'_, R> {
    fn read(&mut self, buf: &mut [u8]) -> io::Result<usize> {
        if CANCEL.load(Ordering::Relaxed) {
            return Err(io::Error::new(io::ErrorKind::Interrupted, "cancelled"));
        }
        let n = self.inner.read(buf)?;
        if n > 0 {
            DONE.fetch_add(n as u64, Ordering::Relaxed);
        }
        Ok(n)
    }
}

fn write_tar(items: &[Item], temp: &Path, format: &str) -> Result<(), Failure> {
    let file = File::create(temp)
        .map_err(|err| Failure::new(format!("无法创建压缩包：{err}"), "other"))?;
    let out = BufWriter::new(file);
    match format {
        "tar" => {
            let mut builder = tar::Builder::new(out);
            write_tar_entries(&mut builder, items)?;
            let mut out = builder
                .into_inner()
                .map_err(|err| Failure::new(format!("写入 tar 失败：{err}"), "other"))?;
            out.flush()
                .map_err(|err| Failure::new(format!("写入 tar 失败：{err}"), "other"))?;
        }
        "tar.gz" => {
            let encoder = flate2::write::GzEncoder::new(out, flate2::Compression::default());
            let mut builder = tar::Builder::new(encoder);
            write_tar_entries(&mut builder, items)?;
            let encoder = builder
                .into_inner()
                .map_err(|err| Failure::new(format!("写入 tar.gz 失败：{err}"), "other"))?;
            encoder
                .finish()
                .map_err(|err| Failure::new(format!("写入 tar.gz 失败：{err}"), "other"))?;
        }
        "tar.xz" => {
            let options = lzma_rust2::XzOptions::default();
            let encoder = lzma_rust2::XzWriter::new(out, options)
                .map_err(|err| Failure::new(format!("写入 tar.xz 失败：{err}"), "other"))?;
            let mut builder = tar::Builder::new(encoder);
            write_tar_entries(&mut builder, items)?;
            let encoder = builder
                .into_inner()
                .map_err(|err| Failure::new(format!("写入 tar.xz 失败：{err}"), "other"))?;
            encoder
                .finish()
                .map_err(|err| Failure::new(format!("写入 tar.xz 失败：{err}"), "other"))?;
        }
        "tar.bz2" => {
            let encoder =
                bzip2::write::BzEncoder::new(out, bzip2::Compression::default());
            let mut builder = tar::Builder::new(encoder);
            write_tar_entries(&mut builder, items)?;
            let encoder = builder
                .into_inner()
                .map_err(|err| Failure::new(format!("写入 tar.bz2 失败：{err}"), "other"))?;
            encoder
                .finish()
                .map_err(|err| Failure::new(format!("写入 tar.bz2 失败：{err}"), "other"))?;
        }
        _ => return Err(Failure::new("不支持的压缩格式", "unsupported")),
    }
    Ok(())
}

fn write_seven_zip(items: &[Item], temp: &Path) -> Result<(), Failure> {
    let file = File::create(temp)
        .map_err(|err| Failure::new(format!("无法创建压缩包：{err}"), "other"))?;
    let mut writer = sevenz_rust2::ArchiveWriter::new(file)
        .map_err(|err| Failure::new(format!("创建 7z 失败：{err}"), "other"))?;
    for item in items {
        check_cancel()?;
        if item.is_dir {
            let entry = sevenz_rust2::ArchiveEntry::new_directory(item.name.as_str());
            writer
                .push_archive_entry::<File>(entry, None)
                .map_err(|err| Failure::new(format!("写入 7z 失败：{err}"), "other"))?;
        } else {
            let entry =
                sevenz_rust2::ArchiveEntry::from_path(&item.path, item.name.clone());
            let input = File::open(&item.path)
                .map_err(|err| Failure::new(format!("无法读取「{}」：{err}", item.name), "other"))?;
            let reader = ProgressReader { inner: input };
            writer
                .push_archive_entry(entry, Some(reader))
                .map_err(|err| {
                    if CANCEL.load(Ordering::Relaxed) {
                        cancelled()
                    } else {
                        Failure::new(format!("写入 7z 失败：{err}"), "other")
                    }
                })?;
        }
    }
    let file = writer
        .finish()
        .map_err(|err| Failure::new(format!("写入 7z 失败：{err}"), "other"))?;
    file.sync_all()
        .map_err(|err| Failure::new(format!("写入 7z 失败：{err}"), "other"))?;
    Ok(())
}

struct TempCleanup {
    path: PathBuf,
    keep: bool,
}

impl TempCleanup {
    fn new(path: PathBuf) -> Self {
        Self { path, keep: false }
    }
}

impl Drop for TempCleanup {
    fn drop(&mut self) {
        if !self.keep {
            let _ = fs::remove_file(&self.path);
        }
    }
}

fn split_file(
    temp: &Path,
    dest_dir: &Path,
    name: &str,
    split_bytes: u64,
    written: &mut Vec<PathBuf>,
) -> Result<Vec<(String, u64)>, Failure> {
    let mut source = File::open(temp)
        .map_err(|err| Failure::new(format!("无法打开临时压缩包：{err}"), "other"))?;
    let mut out = Vec::new();
    let mut index = 1u32;
    let mut buf = vec![0u8; 1024 * 1024];
    loop {
        check_cancel()?;
        let part_name = format!("{name}.{index:03}");
        if index > 999 {
            return Err(Failure::new("分卷数量超过 999 个，请增大分卷大小", "other"));
        }
        let part_path = dest_dir.join(&part_name);
        let mut part = OpenOptions::new()
            .write(true)
            .create_new(true)
            .open(&part_path)
            .map_err(|err| {
                if err.kind() == io::ErrorKind::AlreadyExists {
                    Failure::new(format!("目标位置已存在同名文件：{part_name}"), "exists")
                } else {
                    Failure::new(format!("无法创建分卷：{err}"), "other")
                }
            })?;
        written.push(part_path.clone());
        let mut left = split_bytes;
        let mut any = false;
        while left > 0 {
            check_cancel()?;
            let want = buf.len().min(left as usize);
            let read = source
                .read(&mut buf[..want])
                .map_err(|err| Failure::new(format!("读取临时压缩包失败：{err}"), "other"))?;
            if read == 0 {
                break;
            }
            any = true;
            part
                .write_all(&buf[..read])
                .map_err(|err| Failure::new(format!("写入分卷失败：{err}"), "other"))?;
            left -= read as u64;
        }
        part.flush()
            .map_err(|err| Failure::new(format!("写入分卷失败：{err}"), "other"))?;
        let size = split_bytes.saturating_sub(left);
        if !any {
            let _ = fs::remove_file(&part_path);
            written.pop();
            break;
        }
        out.push((part_name, size));
        index += 1;
        if left > 0 {
            // 文件已经读完。
            break;
        }
    }
    Ok(out)
}

/// Rust 侧导出（JNI 调用）：执行一次压缩，返回 JSON。
pub(crate) fn create_json(spec_json: &str) -> String {
    let req: Request = match serde_json::from_str(spec_json) {
        Ok(req) => req,
        Err(err) => return failure(format!("压缩参数无效：{err}"), "other"),
    };
    let Some(_guard) = BusyGuard::acquire() else {
        return failure("已有压缩任务正在运行，请稍后再试", "busy");
    };
    match create(&req) {
        Ok(value) => value.to_string(),
        Err(err) => failure(err.message, err.code),
    }
}

fn create(req: &Request) -> Result<Value, Failure> {
    let dest_dir = PathBuf::from(&req.dest_dir);
    if !dest_dir.is_dir() {
        return Err(Failure::new("目标位置不是本机文件夹", "other"));
    }
    let name = req.name.trim();
    if name.is_empty() || name.contains('/') || name.contains('\\') || name == "." || name == ".." {
        return Err(Failure::new("压缩包名称不合法", "other"));
    }
    let format = req.format.as_str();
    if format == "zip" && req.name.ends_with(".zip") {
        // ok
    }
    let split = req.split_bytes > 0;
    if split && !matches!(format, "zip" | "7z") {
        return Err(Failure::new("分卷压缩目前只支持 ZIP 与 7Z", "unsupported"));
    }
    if !req.password.is_empty() && format != "zip" {
        return Err(Failure::new("只有 ZIP 压缩包支持设置密码（AES-256）", "unsupported"));
    }
    if req.sources.is_empty() {
        return Err(Failure::new("没有要压缩的项目", "other"));
    }
    let mut items = Vec::new();
    let mut visited = HashSet::new();
    for source in &req.sources {
        let path = Path::new(source);
        let Some(file_name) = path.file_name().map(|n| n.to_string_lossy().into_owned()) else {
            continue;
        };
        collect_source(path, &file_name, &mut items, &mut visited)?;
    }
    if items.is_empty() {
        return Err(Failure::new("没有可压缩的项目", "other"));
    }
    let total: u64 = items.iter().map(|item| item.size).sum();
    TOTAL.store(total, Ordering::Relaxed);
    let files_count = items.iter().filter(|item| !item.is_dir).count();
    let dirs_count = items.iter().filter(|item| item.is_dir).count();

    let final_path = dest_dir.join(name);
    if split {
        let first = dest_dir.join(format!("{name}.001"));
        if first.exists() {
            return Err(Failure::new(format!("目标位置已存在同名文件：{}", first.file_name().unwrap_or_default().to_string_lossy()), "exists"));
        }
    } else if final_path.exists() {
        return Err(Failure::new(format!("目标位置已存在同名文件：{name}"), "exists"));
    }

    let temp_name = format!(".arke-tmp-{}-{}.part", std::process::id(), unique_suffix());
    let temp_path = dest_dir.join(temp_name);
    let mut cleanup = TempCleanup::new(temp_path.clone());
    match format {
        "zip" => write_zip(&items, &temp_path, &req.password)?,
        "7z" => write_seven_zip(&items, &temp_path)?,
        "tar" | "tar.gz" | "tar.xz" | "tar.bz2" => write_tar(&items, &temp_path, format)?,
        other => return Err(Failure::new(format!("不支持的压缩格式：{other}"), "unsupported")),
    }
    check_cancel()?;

    let mut out_files: Vec<(String, u64)> = Vec::new();
    if split {
        let mut written = Vec::new();
        let result = split_file(&temp_path, &dest_dir, name, req.split_bytes, &mut written);
        match result {
            Ok(parts) => out_files = parts,
            Err(err) => {
                for path in written {
                    let _ = fs::remove_file(path);
                }
                return Err(err);
            }
        }
        cleanup.keep = false; // 让 Drop 删除临时文件
    } else {
        fs::rename(&temp_path, &final_path)
            .map_err(|err| Failure::new(format!("保存压缩包失败：{err}"), "other"))?;
        cleanup.keep = true;
        let size = fs::metadata(&final_path).map(|m| m.len()).unwrap_or(0);
        out_files.push((name.to_string(), size));
    }

    let files: Vec<Value> = out_files
        .iter()
        .map(|(file_name, size)| {
            json!({
                "name": file_name,
                "path": dest_dir.join(file_name).to_string_lossy(),
                "size": size,
            })
        })
        .collect();
    Ok(json!({
        "ok": true,
        "files": files,
        "filesCount": files_count,
        "dirsCount": dirs_count,
        "bytes": total,
    }))
}

fn unique_suffix() -> u128 {
    static COUNTER: OnceLock<u64> = OnceLock::new();
    let _ = COUNTER.get_or_init(|| 0);
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_nanos())
        .unwrap_or(0)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    /// 压缩任务有全局「同时只跑一个」保护，多线程测试时串行执行。
    static TEST_LOCK: Mutex<()> = Mutex::new(());

    fn temp_dir(tag: &str) -> PathBuf {
        let dir = std::env::temp_dir().join(format!(
            "arke-create-{tag}-{}-{}",
            std::process::id(),
            unique_suffix()
        ));
        fs::create_dir_all(&dir).unwrap();
        dir
    }

    fn make_sources(dir: &Path) -> Vec<String> {
        let src = dir.join("src");
        fs::create_dir_all(src.join("sub")).unwrap();
        let text: String = (0..4000).map(|i| format!("line {i:04} abcdefghijklmnopqrstuvwxyz\n")).collect();
        fs::write(src.join("alpha.txt"), text).unwrap();
        fs::write(src.join("sub").join("beta.md"), "# beta\n\nhello\n").unwrap();
        vec![
            src.join("alpha.txt").to_string_lossy().into_owned(),
            src.join("sub").to_string_lossy().into_owned(),
        ]
    }

    fn spec(sources: &[String], dest: &Path, name: &str, format: &str) -> String {
        json!({
            "sources": sources,
            "destDir": dest.to_string_lossy(),
            "name": name,
            "format": format,
            "password": "",
            "splitBytes": 0,
        })
        .to_string()
    }

    fn created(result: &str) -> Value {
        let value: Value = serde_json::from_str(result).unwrap();
        assert_eq!(value["ok"], true, "{result}");
        value
    }

    #[test]
    fn creates_zip_and_lists_and_extracts() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("zip");
        let sources = make_sources(&dir);
        let result = create_json(&spec(&sources, &dir, "out.zip", "zip"));
        let value = created(&result);
        let path = value["files"][0]["path"].as_str().unwrap().to_owned();
        assert!(Path::new(&path).is_file());
        let listing = crate::archive::entries_path_json(&path, 100, None);
        assert!(listing.contains("alpha.txt") && listing.contains("sub/beta.md"), "{listing}");
        let dest = dir.join("extract");
        fs::create_dir_all(&dest).unwrap();
        let extracted = crate::archive::extract_one_json(&path, "sub/beta.md", dest.to_str().unwrap(), None);
        assert!(extracted.contains("\"ok\":true"), "{extracted}");
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn creates_encrypted_zip_with_aes_and_checks_password() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("zip-aes");
        let sources = make_sources(&dir);
        let req = json!({
            "sources": sources,
            "destDir": dir.to_string_lossy(),
            "name": "secret.zip",
            "format": "zip",
            "password": "s3cret-pass",
            "splitBytes": 0,
        })
        .to_string();
        let value = created(&create_json(&req));
        let path = value["files"][0]["path"].as_str().unwrap().to_owned();
        let no_pw = crate::archive::entries_path_json(&path, 100, None);
        assert!(no_pw.contains("\"ok\":true") && no_pw.contains("\"encrypted\":true"), "{no_pw}");
        let dest = dir.join("extract");
        fs::create_dir_all(&dest).unwrap();
        let without = crate::archive::extract_one_json(&path, "alpha.txt", dest.to_str().unwrap(), None);
        assert!(without.contains("\"ok\":false"), "{without}");
        let wrong = crate::archive::extract_one_json(&path, "alpha.txt", dest.to_str().unwrap(), Some("wrong"));
        assert!(wrong.contains("\"ok\":false"), "{wrong}");
        let dest2 = dir.join("extract-ok");
        fs::create_dir_all(&dest2).unwrap();
        let ok = crate::archive::extract_one_json(&path, "alpha.txt", dest2.to_str().unwrap(), Some("s3cret-pass"));
        assert!(ok.contains("\"ok\":true"), "{ok}");
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn creates_split_zip_and_reads_volumes() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("zip-split");
        let sources = make_sources(&dir);
        let req = json!({
            "sources": sources,
            "destDir": dir.to_string_lossy(),
            "name": "parts.zip",
            "format": "zip",
            "password": "",
            "splitBytes": 1024,
        })
        .to_string();
        let value = created(&create_json(&req));
        let files = value["files"].as_array().unwrap();
        assert!(files.len() >= 3, "{value}");
        assert!(files[0]["name"].as_str().unwrap().ends_with("parts.zip.001"));
        let first = files[0]["path"].as_str().unwrap().to_owned();
        assert!(!dir.join("parts.zip").exists());
        let listing = crate::archive::entries_path_json(&first, 100, None);
        assert!(listing.contains("\"ok\":true") && listing.contains("alpha.txt"), "{listing}");
        let dest = dir.join("extract");
        fs::create_dir_all(&dest).unwrap();
        let extracted = crate::archive::extract_one_json(&first, "sub/beta.md", dest.to_str().unwrap(), None);
        assert!(extracted.contains("\"ok\":true"), "{extracted}");
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn creates_7z_and_split_7z() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("7z");
        let sources = make_sources(&dir);
        let value = created(&create_json(&spec(&sources, &dir, "out.7z", "7z")));
        let path = value["files"][0]["path"].as_str().unwrap().to_owned();
        let listing = crate::archive::entries_path_json(&path, 100, None);
        assert!(listing.contains("\"ok\":true") && listing.contains("alpha.txt"), "{listing}");

        let req = json!({
            "sources": sources,
            "destDir": dir.to_string_lossy(),
            "name": "parts.7z",
            "format": "7z",
            "password": "",
            "splitBytes": 512,
        })
        .to_string();
        let split = created(&create_json(&req));
        let files = split["files"].as_array().unwrap();
        assert!(files.len() >= 2, "{split}");
        let first = files[0]["path"].as_str().unwrap().to_owned();
        let listing = crate::archive::entries_path_json(&first, 100, None);
        assert!(listing.contains("\"ok\":true") && listing.contains("sub/beta.md"), "{listing}");
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn creates_tar_variants_and_reads_them() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("tar");
        let sources = make_sources(&dir);
        for (format, name) in [
            ("tar", "out.tar"),
            ("tar.gz", "out.tar.gz"),
            ("tar.xz", "out.tar.xz"),
            ("tar.bz2", "out.tar.bz2"),
        ] {
            let value = created(&create_json(&spec(&sources, &dir, name, format)));
            let path = value["files"][0]["path"].as_str().unwrap().to_owned();
            let listing = crate::archive::entries_path_json(&path, 100, None);
            assert!(listing.contains("\"ok\":true") && listing.contains("alpha.txt"), "{format}: {listing}");
            let dest = dir.join(format!("extract-{}", format.replace('.', "-")));
            fs::create_dir_all(&dest).unwrap();
            let extracted = crate::archive::extract_one_json(&path, "alpha.txt", dest.to_str().unwrap(), None);
            assert!(extracted.contains("\"ok\":true"), "{format}: {extracted}");
        }
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn rejects_password_on_non_zip_and_split_on_tar() {
        let _serial = TEST_LOCK.lock().unwrap_or_else(|e| e.into_inner());
        let dir = temp_dir("reject");
        let sources = make_sources(&dir);
        let req = json!({
            "sources": sources,
            "destDir": dir.to_string_lossy(),
            "name": "x.tar",
            "format": "tar",
            "password": "x",
            "splitBytes": 0,
        })
        .to_string();
        assert!(create_json(&req).contains("\"ok\":false"));
        let req = json!({
            "sources": sources,
            "destDir": dir.to_string_lossy(),
            "name": "x.tar.gz",
            "format": "tar.gz",
            "password": "",
            "splitBytes": 1024,
        })
        .to_string();
        assert!(create_json(&req).contains("\"ok\":false"));
        let _ = fs::remove_dir_all(&dir);
    }
}
