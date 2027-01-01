package com.lx.manager.core.files

import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.NodeIo
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.nativebridge.ArkeNative
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.lx.manager.core.i18n.tr

/** 创建压缩包时可选的格式。密码仅 ZIP（AES-256）；分卷仅 ZIP / 7Z（`.001`、`.002`…）。 */
enum class CompressFormat(
    val id: String,
    val label: String,
    val extension: String,
    val supportsPassword: Boolean,
    val supportsSplit: Boolean,
) {
    ZIP("zip", "ZIP", ".zip", supportsPassword = true, supportsSplit = true),
    SEVEN_ZIP("7z", "7Z", ".7z", supportsPassword = false, supportsSplit = true),
    TAR("tar", "TAR", ".tar", supportsPassword = false, supportsSplit = false),
    TAR_GZ("tar.gz", "TAR.GZ", ".tar.gz", supportsPassword = false, supportsSplit = false),
    TAR_XZ("tar.xz", "TAR.XZ", ".tar.xz", supportsPassword = false, supportsSplit = false),
    TAR_BZ2("tar.bz2", "TAR.BZ2", ".tar.bz2", supportsPassword = false, supportsSplit = false),
}

/** 一次压缩请求：名称不含扩展名，实际文件名由格式决定。 */
data class ArchiveCompressRequest(
    val format: CompressFormat = CompressFormat.ZIP,
    val baseName: String,
    val password: String = "",
    val splitBytes: Long = 0L,
)

data class ArchiveCreateOutcome(
    val files: List<StorageNode>,
    val firstName: String,
    val fileCount: Int,
    val dirCount: Int,
    val sourceBytes: Long,
    val partCount: Int,
)

object ArchiveCreator {

    /** 全部源与目标都是本机路径时，可使用 Rust 高级创建（多格式 / 加密 / 分卷）。 */
    fun supportsAdvanced(sources: List<Entry>, destFolder: StorageNode): Boolean =
        destFolder is LocalNode && sources.isNotEmpty() && sources.all { it.node is LocalNode }

    /** 去掉用户可能手工输入的扩展名与首尾空白，得到不含扩展名的基名。 */
    fun cleanBaseName(raw: String, format: CompressFormat): String {
        var name = raw.trim()
        if (name.endsWith(format.extension, ignoreCase = true)) {
            name = name.dropLast(format.extension.length).trimEnd()
        }
        name = name.trimEnd('.')
        return name.ifBlank { tr("压缩包") }
    }

    private fun uniqueFileName(destFolder: StorageNode, baseName: String, format: CompressFormat, split: Boolean): String {
        val ext = format.extension
        if (!split) return NodeIo.uniqueName(destFolder, baseName + ext)
        var index = 0
        while (true) {
            val suffix = if (index == 0) "" else " ($index)"
            val candidate = "$baseName$suffix$ext"
            if (destFolder.child("$candidate.001") == null && destFolder.child(candidate) == null) return candidate
            index++
        }
    }

    /**
     * 创建压缩包。本机路径走 Rust（支持 zip/7z/tar 系列、ZIP AES-256 加密、zip/7z 分卷）；
     * SAF / 网络位置只支持普通 ZIP（ZipCreator 流式实现，不支持密码与分卷）。
     */
    suspend fun create(
        sources: List<Entry>,
        destFolder: StorageNode,
        request: ArchiveCompressRequest,
        onProgress: (done: Long, total: Long) -> Unit = { _, _ -> },
    ): ArchiveCreateOutcome {
        if (sources.isEmpty()) throw IOException(tr("没有要压缩的项目"))
        val base = cleanBaseName(request.baseName, request.format)
        val password = if (request.format.supportsPassword) request.password else ""
        val splitBytes = if (request.format.supportsSplit) request.splitBytes.coerceAtLeast(0L) else 0L

        if (!supportsAdvanced(sources, destFolder)) {
            if (request.format != CompressFormat.ZIP || password.isNotEmpty() || splitBytes > 0L) {
                throw IOException(tr("仅本机文件夹支持该压缩格式、加密或分卷；当前选择只支持普通 ZIP"))
            }
            val name = NodeIo.uniqueName(destFolder, base + request.format.extension)
            val outcome = ZipCreator.create(sources, destFolder, name) { done, total, _ ->
                onProgress(done, total)
            }
            return ArchiveCreateOutcome(
                files = listOf(outcome.node),
                firstName = outcome.name,
                fileCount = outcome.files,
                dirCount = outcome.dirs,
                sourceBytes = outcome.bytes,
                partCount = 1,
            )
        }

        val fileName = uniqueFileName(destFolder, base, request.format, split = splitBytes > 0L)
        val spec = JSONObject().apply {
            put("sources", JSONArray(sources.map { (it.node as LocalNode).file.absolutePath }))
            put("destDir", (destFolder as LocalNode).file.absolutePath)
            put("name", fileName)
            put("format", request.format.id)
            put("password", password)
            put("splitBytes", splitBytes)
        }.toString()

        val result = runNativeCreate(spec, onProgress)
        if (!result.ok) {
            if (result.errorCode == "cancelled") throw CancellationException(result.error ?: tr("已取消压缩"))
            throw IOException(result.error ?: tr("压缩失败"))
        }
        val files = result.files.mapNotNull { created -> destFolder.child(created.name) }
        if (files.isEmpty()) throw IOException(tr("压缩完成但找不到生成的压缩包"))
        return ArchiveCreateOutcome(
            files = files,
            firstName = result.files.first().name,
            fileCount = result.filesCount,
            dirCount = result.dirsCount,
            sourceBytes = result.bytes,
            partCount = result.files.size,
        )
    }

    /** 调用阻塞的原生压缩，同时轮询进度；任务取消时通知原生层尽快停止。 */
    private suspend fun runNativeCreate(
        spec: String,
        onProgress: (Long, Long) -> Unit,
    ): com.lx.manager.nativebridge.NativeArchiveCreateResult = coroutineScope {
        val result = CompletableDeferred<com.lx.manager.nativebridge.NativeArchiveCreateResult>()
        val worker = launch(Dispatchers.IO) {
            result.complete(ArkeNative.archiveCreate(spec))
        }
        val poller = launch {
            while (isActive) {
                delay(160)
                ArkeNative.archiveCreateProgress()?.let { (done, total) -> onProgress(done, total) }
            }
        }
        try {
            val outcome = result.await()
            ArkeNative.archiveCreateProgress()?.let { (done, total) -> onProgress(done, total) }
            outcome
        } catch (ce: CancellationException) {
            ArkeNative.archiveCreateCancel()
            throw ce
        } finally {
            poller.cancel()
            // 取消路径下等原生线程退出，避免后台还在写文件时界面已认为任务结束。
            withContext(NonCancellable) { worker.join() }
        }
    }
}
