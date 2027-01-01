package com.lx.manager.core.intent

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

/**
 * 把外部应用传进来的 `content://` 地址尽量还原成本机真实路径。
 * 这样「用其他应用打开（选 LX）」的文件在关闭预览后，能直接停在它所在的目录。
 *
 * 支持两类常见来源：
 * - 文档提供方（系统文件管理器 / 下载 / SD 卡）：`primary:…`、`<卷 UUID>:…`、`raw:/…`、`home:…`；
 * - MediaStore：查 `_data` 列得到文件路径。
 * 解析不了（第三方私有 FileProvider 等）返回 null，调用方退回内容 URI 直读。
 */
object ContentPath {

    /**
     * 解析文档 ID：
     * - `primary:Download/a.zip` → `<primaryRoot>/Download/a.zip`
     * - `<卷 UUID>:DCIM/x.jpg` → `/storage/<卷 UUID>/DCIM/x.jpg`
     * - `raw:/storage/…` → 该绝对路径
     * - `home:a.txt` → `<primaryRoot>/Documents/a.txt`
     *
     * 路径里带 `..` 或格式不认识时返回 null。
     */
    fun resolveDocumentId(docId: String, primaryRoot: File, volumeRoot: (String) -> File): File? {
        if (docId.isBlank()) return null
        if (docId.startsWith("raw:")) {
            val path = docId.removePrefix("raw:")
            if (!path.startsWith("/")) return null
            val parts = path.split('/').filter { it.isNotEmpty() }
            if (parts.any { it == ".." }) return null
            return File("/", parts.joinToString("/"))
        }
        val (volume, rel) = when {
            docId.startsWith("home:") -> "primary" to "Documents/" + docId.removePrefix("home:").trimStart('/')
            docId.contains(':') -> {
                val colon = docId.indexOf(':')
                docId.substring(0, colon) to docId.substring(colon + 1)
            }
            else -> return null
        }
        if (volume.isEmpty()) return null
        val parts = rel.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.any { it == ".." }) return null
        val root = if (volume == "primary") primaryRoot else volumeRoot(volume)
        // 整卷（rel 为空）就是根目录本身
        if (parts.isEmpty()) return root
        return File(root, parts.joinToString("/"))
    }

    /** 依次尝试文档 ID 与 MediaStore 的 `_data` 列，得到存在且可读的本机文件或目录。 */
    fun resolve(context: Context, uri: Uri): File? {
        val app = context.applicationContext
        val primaryRoot = Environment.getExternalStorageDirectory()
        val fromDoc = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            ?.let { resolveDocumentId(it, primaryRoot) { volume -> File("/storage", volume) } }
        if (fromDoc != null && fromDoc.exists() && (fromDoc.isDirectory || fromDoc.canRead())) {
            return fromDoc
        }
        val fromMedia = runCatching {
            app.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return fromMedia?.takeIf { it.isNotBlank() }?.let(::File)
            ?.takeIf { it.exists() && (it.isDirectory || it.canRead()) }
    }
}
