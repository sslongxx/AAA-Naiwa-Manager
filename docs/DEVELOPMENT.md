# 开发与构建说明（DEVELOPMENT）

本文面向开发者，说明项目的技术架构、代码结构、构建方式、签名与测试。日常使用说明请看 [使用指南](USER_GUIDE.md)（[English](USER_GUIDE.en.md)），参与贡献的约定请看根目录 [CONTRIBUTING.md](../CONTRIBUTING.md)。

## 1. 技术栈与基本形态

- **界面与业务层**：Kotlin + Jetpack Compose（Material 3 组件与自有 Arke 主题），单 Activity（`MainActivity`）+ `BrowserViewModel` 驱动。
- **原生核心层**：直接复用上游桌面文件管理器 [Arke](https://github.com/Koimsurai/Arke) 的 Rust crate（`arke-core`、`arke-formats`、`arke-remote`），锁定版本 **Arke v0.15.2**（`rev = a49b6f815aa33fb1c9ad2e3602560ee473d2afd4`）。
- **桥接方式**：自研 Rust crate `arke-android-bridge`（`cdylib`，产物 `libarke_android.so`）通过 **41 个 JNI 导出函数**与 Kotlin 通信，返回值以 JSON 字符串承载。
- **发布形态**：两个 Gradle product flavor（`naiwa` / `standard`）× 两种 ABI（`arm64-v8a` / `x86_64`），每次正式发版产出 4 个签名 APK。

## 2. 代码体量与测试基线（实测）

以下数字是对当前工作区的直接统计，随功能迭代会变，仅作为体量参考：

| 指标 | 实测值 |
| --- | --- |
| Kotlin 生产代码（`main` + 两个 flavor 的 `java`） | 113 个 `.kt` 文件，31,173 行 |
| Rust 桥接层 `rust/arke-android-bridge` | 11 个 `.rs` 文件，6,184 行（不含上游 crate 本体） |
| JNI 导出接口 | 41 个（集中在 `src/lib.rs` 声明导出，逻辑分散在各模块） |
| Kotlin 单元测试 | 137 项 × 2 个构建变体（`testNaiwaDebugUnitTest` + `testStandardDebugUnitTest`） |
| Rust 单元测试 | 44 项（宿主机 `cargo test` 直接运行，不依赖 Android 设备） |
| VectorDrawable 资源 | 252 个 `drawable/*.xml`（文件样式与界面线性图标） |
| 界面英文映射 | `UiText.kt` 的 `EN` 表 879 个键，覆盖代码中约 1,120 处 `tr()` / `trF()` 调用 |

## 3. 架构分层与关键设计

<img src="assets/architecture.png" alt="Android 端架构分层" width="100%" />

```
app/src/main/java/com/lx/manager/
  MainActivity.kt            单 Activity：Intent 路由、权限复查、会话保存
  ui/                        界面层（Jetpack Compose）
    browser/                 浏览页：标签 / 双栏、导航、选择、菜单、搜索、暂存架、压缩对话框、网络位置流程
    preview/                 预览分派：文本 / Markdown、Office、图片、RAW / SVG、音视频、EPUB、PDF、压缩包、APK
    preview/pdf/             轻阅版 PDF 阅读器
    editor/                  文本 / 代码编辑器、行号、语法高亮、查找替换
    settings/                设置页与内置使用指南
    theme/ icons/ trash/ tasks/
  core/
    storage/                 StorageNode（本地 / SAF / RemoteNode）、卷枚举与热插拔、回收站、NodeIo
    remote/                  网络位置 URL 工具、连接存储与 Keystore 加密、原生调用封装
    files/                   文件名与类型、搜索词解析、批量重命名、压缩创建（ArchiveCreator / ZipCreator）、
                             文件夹统计、文本编解码、语法分词、查找替换、撤销重做
    prefs/                   设置、语言、背景图、置顶与暂存架、每文件夹视图记忆、书签、最近访问、会话
    index/ media/ intent/ task/  后台索引、缩略图与背景图、系统入口、任务中心
    i18n/                    中英文映射与模板翻译（tr / trF）
  nativebridge/              ArkeNative（JNI 封装与 JSON 解析）、NativeModels

rust/arke-android-bridge/
  src/lib.rs                 JNI 导出（共 41 个符号）
  src/catalog.rs             排序、筛选、搜索
  src/index.rs               全盘持久索引
  src/preview.rs             文本 / 代码预览与 Markdown HTML
  src/editor.rs              编辑器语法高亮分词（UTF-16 下标）
  src/formats.rs             Office / EPUB 封面 / 压缩包目录 HTML / 图片信息 / RAW
  src/archive.rs             压缩包列目录、解压、单文件读取、zip 包内修改
  src/archive_create.rs      压缩创建（ZIP / 7Z / TAR 系列、AES-256 加密、分卷）
  src/archive/extra.rs       tar.xz / bz2 / zst 与 RAR4 / RAR5 解码、分卷
  src/remote.rs              网络位置会话、WebDAV / FTP 传输、known_hosts、错误码

上游依赖（cargo git，Arke v0.15.2 · a49b6f815aa33fb1c9ad2e3602560ee473d2afd4）：
  arke-core、arke-formats、arke-remote
```

- Kotlin 与 Rust 之间通过 41 个 JNI 函数通信，返回 JSON 字符串；错误以稳定错误码和中文文案区分。
- 搜索采用快照轮询：Rust 后台线程遍历目录并写入快照，Kotlin 每 120 ms 读取一次，通过 `generation` 丢弃过期结果，避免在 JNI 回调线程中跨线程调用 Java。
- 主题与图标依据上游 `crates/ui/assets`、`crates/ui/src/theme.rs`、`file_art.rs`、`crates/core/src/file_look.rs` 的设计规范转换而来（SVG 转为 Android VectorDrawable），未复制上游 Rust 界面源码。
- 两个 ABI 的预编译库 `libarke_android.so` 已提交在 `app/src/main/jniLibs/`，仅构建 APK 时不需要安装 Rust 与 NDK。

### 3.1 统一存储抽象（StorageNode）

文件操作不直接散落调用 `java.io.File`，而是统一经过 `StorageNode` 接口：本机文件（`LocalNode`）、SAF 文档（`SafNode`）、网络位置（`RemoteNode`）实现同一套列目录、读写流、改名、删除等操作。浏览、筛选、预览、压缩与任务中心都基于这一层，因此同一个功能可以跨本地与网络位置复用（回收站例外：仅本机与 SAF 进回收站，网络位置明确走永久删除）。

### 3.2 后台任务与系统保活

复制、移动、删除、压缩、解压、接收分享等长任务统一提交到 `TaskManager`（应用级串行队列），由 `dataSync` 前台服务保活并发通知栏进度；同名冲突通过回调挂起等待用户在对话框或通知里选择「保留两者 / 覆盖 / 跳过」。单文件网络传输进度按文件粒度汇报（详见指南限制章节）。

### 3.3 双 flavor 结构

| 目录 | 作用 |
| --- | --- |
| `app/src/main/` | 两个版本共享的全部界面、业务逻辑、Rust `.so` 与大部分资源 |
| `app/src/naiwa/java/.../Branding.kt` | 奶蛙版品牌常量与 `appName()`：`APP_NAME = "AAA奶蛙管理器"`、`APP_NAME_EN = "AAA Naiwa Manager"`、包名 `com.lx.manager` |
| `app/src/standard/java/.../Branding.kt` | 标准版 `Branding.kt`：`APP_NAME = "LX管理器"`、`APP_NAME_EN = "LX Manager"`、包名 `com.lx.manager.standard` |
| `app/src/naiwa/res/`、`app/src/standard/res/` | 各自的启动图标与 `strings.xml`（含 `values-en/strings.xml` 英文应用名） |
| `app/src/naiwa/assets/samples/`、`app/src/standard/assets/samples/` | 各自写入应用专属目录的欢迎示例（内置指南 `guide_zh.md` / `guide_en.md` 在 `main/assets/guide/` 共享） |

两个 flavor 的共享代码**必须放在 `main` source set**；不要把只针对一个版本的功能写进 flavor 目录。

## 4. 构建

### 环境要求

- JDK 17 及以上
- Android SDK：platform 36、build-tools 36.1.0
- 仅重新编译 Rust 时需要：Android NDK 27.3.13750724、Rust 1.100.0（`rust/rust-toolchain.toml` 会自动切换）

### 构建调试包

```bash
./gradlew :app:assembleNaiwaDebug :app:assembleStandardDebug
# 产物：app/build/outputs/apk/naiwa/debug/app-naiwa-arm64-v8a-debug.apk
#       app/build/outputs/apk/naiwa/debug/app-naiwa-x86_64-debug.apk
#       app/build/outputs/apk/standard/debug/app-standard-arm64-v8a-debug.apk
#       app/build/outputs/apk/standard/debug/app-standard-x86_64-debug.apk
```

### 构建正式签名包

正式签名配置从仓库根目录的 `keystore.properties` 读取（该文件与密钥库均不纳入版本控制），也可以通过环境变量提供：

```properties
storeFile=keystore/arke-release.p12
storePassword=...
keyAlias=Arke Android Key
keyPassword=...
```

对应的环境变量为 `ARKE_KEYSTORE_FILE`、`ARKE_KEYSTORE_PASSWORD`、`ARKE_KEY_ALIAS`、`ARKE_KEY_PASSWORD`，优先级高于 `keystore.properties`。

```bash
./gradlew :app:assembleNaiwaRelease :app:assembleStandardRelease
# 产物：app/build/outputs/apk/naiwa/release/app-naiwa-arm64-v8a-release.apk（奶蛙版）
#       app/build/outputs/apk/naiwa/release/app-naiwa-x86_64-release.apk
#       app/build/outputs/apk/standard/release/app-standard-arm64-v8a-release.apk（标准版）
#       app/build/outputs/apk/standard/release/app-standard-x86_64-release.apk
```

没有提供签名配置时，`assembleNaiwaRelease` / `assembleStandardRelease` 仍然可以完成编译，但产物为未签名包。正式密钥由项目维护者保管，当前密钥库使用 PKCS12、RSA 4096 位、别名 `Arke Android Key`，同一张证书同时输出 v1（JAR）+ v2 + v3 签名。调试签名与正式签名不同，已安装调试版的设备需要先卸载才能安装正式签名包。

### 重新编译 Rust 桥接层

```bash
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk
./scripts/build-rust.sh              # 默认编译 arm64-v8a 与 x86_64
# 或通过 Gradle 调用：
./gradlew :app:buildRust :app:assembleNaiwaDebug :app:assembleStandardDebug
```

编译产物会覆盖 `app/src/main/jniLibs/{arm64-v8a,x86_64}/libarke_android.so`。

### 单元测试

```bash
./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest   # Kotlin 130 项 × 2 个版本
cd rust && cargo test                # Rust 44 项（不依赖 Android）
```

### 安装到设备

```bash
adb install -r app/build/outputs/apk/standard/release/app-standard-arm64-v8a-release.apk
# 奶蛙版：app/build/outputs/apk/naiwa/release/app-naiwa-arm64-v8a-release.apk
# x86_64 设备请把文件名中的 arm64-v8a 换成 x86_64
```

### 升级上游 Arke

修改 `rust/Cargo.toml` 中的 `rev`，执行 `./scripts/build-rust.sh` 重新交叉编译；`cd rust && cargo test` 通过后再构建 APK。若上游修改了公开接口，需要同步调整 `rust/arke-android-bridge` 中的封装。

## 5. 测试与 CI 对应关系

仓库的 `.github/workflows/ci.yml` 会在推送到 `main` 和 Pull Request 时跑两个 job：

1. **Android 编译与 Kotlin 单测**：`./gradlew :app:testNaiwaDebugUnitTest :app:testStandardDebugUnitTest --no-daemon --console=plain`
2. **Rust 桥接层自测**：在 `rust/` 目录运行 `cargo test`（工具链 `1.100.0`）

本地提交前建议额外跑一遍 Release 构建，确认 R8/资源合并与签名配置没问题：

```bash
./gradlew :app:assembleNaiwaRelease :app:assembleStandardRelease
```

### 5.1 写测试时的约定与注意点

- **纯逻辑优先写成纯 Kotlin 函数**：如 `core/files/SearchQuery.kt`（搜索词规范化）、`ArchiveListing.kt`（包内搜索与勾选展开）、`BatchRename` 等，这类代码可以直接写 JVM JUnit 测试，跑得快、不依赖模拟器。
- **Android 类型在本地单测中返回默认值**：`app/build.gradle.kts` 开启了 `testOptions.unitTests.isReturnDefaultValues = true`，本地单测里 `android.net.Uri.parse`、`android.content.Intent` 构造等方法会返回 `null`/默认值而不是真实对象；不要在没有 Robolectric 的前提下在 JVM 单测里断言 `Uri` / `Intent` 行为，把可测逻辑抽成纯函数再测。
- **原生库在 JVM 单测中不可用**：`ArkeNative.isLoaded` 为 `false`，`filterEntries` 等函数会自动走 Kotlin 兜底分支；真正依赖 Rust 规则的测试请写在 `rust/arke-android-bridge/src/**` 的 `#[cfg(test)]` 中（上游 crate 可在宿主机直接运行）。
- **Rust 全局单例测试要串行加锁**：持久索引服务（`index.rs` 的 `INDEX_TEST_LOCK`）和目录树缓存（`archive/tests.rs` 的 `TEST_TREE_CACHE_LOCK`）是进程级全局状态，多测试并行互相重启/驱逐会导致偶发失败；新增涉及这些全局状态的测试时，请加对应的 `static ...: Mutex<()>` 串行锁。

## 6. 国际化（i18n）实现机制

- **快照状态**：当前语言存于 `UiLang.english`（Compose 可观察的快照布尔值）。`tr(zh)` 在英文开启时查 `EN` 映射表，查不到退回中文原文；动态模板用 `trF("... %1\$s ...", arg)`（底层 `String.format`），在 Kotlin 字符串里写占位符 `$` 必须写成 `\$`。
- **不要在定义处固化语言**：枚举常量（`label` / `description`）和顶层 `val` 列表**不要**包 `tr()`——它们只在类加载/首次访问时求值一次，运行时切语言不会变。定义处保留中文原文，**在使用处（Composable 或函数体内）调用 `tr(item.label)`**。`SearchBars.kt` 的类型芯片和工具栏动作都是按这个方式写的。
- **切换语言后的刷新链**：`ArkeApp` 在 `language` 变化时调用 `BrowserViewModel.refreshForLanguageChange()`（重列各栏目录刷新卷名、同步标签标题、重算索引覆盖范围标签），并在 Android 13+ 通过 `LocaleManager.applicationLocales` 同步系统「应用语言」，让桌面图标下的应用名跟随语言（同时有 `values-en/strings.xml` 兜底英文资源）。
- **覆盖率自检**：提交前可用下面的脚本检查有没有漏写英文的 `tr()` / `trF()` 字面量调用（`\$` 转义在比较时两边一致即可）：

```python
import re, glob
src_u = open('app/src/main/java/com/lx/manager/core/i18n/UiText.kt', encoding='utf-8').read()
s = src_u.index('private val EN'); e = src_u.index('\n)', s)
keys = set(re.findall(r'"((?:[^"\\]|\\.)*)"\s+to\s+', src_u[s:e]))
pat = re.compile(r'\btr(?:F)?\(\s*"((?:[^"\\\n]|\\.)*)"')
miss = set()
for p in glob.glob('app/src/main/java/**/*.kt', recursive=True):
    if p.endswith('UiText.kt'):
        continue
    for m in pat.finditer(open(p, encoding='utf-8').read()):
        if m.group(1) not in keys:
            miss.add(m.group(1))
print('missing EN entries:', len(miss), sorted(miss)[:20])
```

## 7. 文档与版本号分工（维护约定）

| 文件 | 定位与更新时机 |
| --- | --- |
| `README.md` / `README.en.md` | 面向普通用户，保持简洁直观；两版结构一一对应，详细内容链接到其他文档，不堆技术细节 |
| `docs/USER_GUIDE.md` / `docs/USER_GUIDE.en.md` | 详细使用说明与**已知限制/常见问题的权威来源**；改动用户可见行为、已知限制时同步更新 |
| `app/src/main/assets/guide/guide_zh.md` / `guide_en.md` | 随 APK 内置的使用指南，**必须与 `docs/USER_GUIDE*.md` 逐字节一致**（直接复制过去并 `diff` 检查）；App 会按内容哈希在未改动时自动刷新 |
| `docs/DEVELOPMENT.md` | 本文：架构、构建、测试、技术约定 |
| `CONTRIBUTING.md` | 如何反馈、提 PR、提交前自检、代码与文档约定 |
| `CHANGELOG.md` | 每个版本的新增、变更与限制（顶部倒序追加，最新版本在最上） |

**发布一个版本时版本号与文档要同步的位置**（版本号在 `app/build.gradle.kts` 的 `versionCode` / `versionName`）：

1. `app/src/main/java/com/lx/manager/ui/settings/SettingsSections.kt` 的 `SettingsValues.versionName` 默认值；
2. `app/src/main/java/com/lx/manager/ui/browser/BrowserDialogs.kt` 关于页标题中的版本号，并在说明串前补一行该版本更新摘要；
3. `docs/USER_GUIDE.md` 与 `docs/USER_GUIDE.en.md` 顶部「适用版本」行，并同步复制到 `assets/guide/`；
4. `app/src/naiwa/assets/samples/欢迎使用.md` 与 `app/src/standard/assets/samples/欢迎使用.md` 的版本行；
5. `CHANGELOG.md` 顶部新增对应版本条目。

`README.md` 与 `README.en.md` 不写版本号（徽章实时取自 Release），发版时不用改。

## 8. 发布流程（维护者）

1. **全量逻辑检验**：Rust `cargo test`、双变体 Kotlin 单测、Release 构建全部通过；检查 Git 工作区无遗漏改动。
2. **校验签名产物**：用 Android SDK build-tools 的 `aapt dump badging` 确认 4 个 APK 包名正确（`com.lx.manager` / `com.lx.manager.standard`）、`versionCode` 与 `versionName` 一致；用 `apksigner verify --print-certs` 确认签名证书指纹与历史版本一致（确保证书未换，老用户可覆盖安装）。
3. **替换 `dist/`**：`dist/` 是本地交付目录（不进 git），只保留当前版本的 4 个 APK，便于发版上传不串版本。
4. **推送与发布**：推送 `main` 与对应 tag `v<版本>`；创建 GitHub Release，说明写**中英双语**，上传 4 个 APK。若 GitHub API 出现瞬时 500，可先查 Release 是否已创建，再用 REST API 逐个补传资产并核对 `size` 与 `state == "uploaded"`。
