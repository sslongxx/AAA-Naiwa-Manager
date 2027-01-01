package com.lx.manager.core.task

import android.content.Context
import android.net.Uri
import com.lx.manager.core.files.ArchiveChild
import com.lx.manager.core.files.FileNames
import com.lx.manager.core.intent.ReceiveStore
import com.lx.manager.core.intent.ReceiveTarget
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.NodeIo
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.nativebridge.ArkeNative
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

/** 由界面直接提交给 [TaskManager] 的任务构造器（与界面状态无关的操作）。 */
object TaskOperations {
    /**
     * 解压一个本机压缩包到它旁边的同名文件夹。原生解压只有一个后台实例，
     * 串行队列保证同一时间只跑一个解压任务；取消时通知原生线程并等它收尾。
     */
    fun extract(
        entry: Entry,
        destParent: StorageNode? = null,
        password: String? = null,
    ): TaskSpec = TaskSpec(
        kind = TaskKind.EXTRACT,
        title = trF("解压「%1\$s」", entry.name),
    ) { ctx -> runExtract(entry, destParent, password, ctx) }

    private suspend fun runExtract(
        entry: Entry,
        destParent: StorageNode?,
        password: String?,
        ctx: TaskScope,
    ): TaskResult = TaskResult(message = extractOne(entry, destParent, destFolderName = null, flat = false, password = password, ctx = ctx))

    /**
     * 部分解压：把选中的包内条目按包内相对路径解到本机目录 [destDir]。
     * 目录先建好再写文件；同名文件自动改名（「名字 (1).扩展名」）不覆盖已有文件。
     * 走任务中心：有逐项进度、可取消；单条失败不阻断其余。
     */
    fun extractPicked(
        archiveFile: File,
        archiveLabel: String,
        picks: List<ArchiveChild>,
        destDir: File,
        password: String?,
    ): TaskSpec = TaskSpec(
        kind = TaskKind.EXTRACT,
        title = trF("解压所选（%1\$s 项）", picks.count { !it.isDir }),
    ) { ctx ->
        if (!archiveFile.isFile) throw IOException(tr("找不到压缩包所在文件夹"))
        if (!destDir.isDirectory && !destDir.mkdirs()) {
            throw IOException(trF("无法创建接收文件夹：%1\$s", destDir.absolutePath))
        }
        val files = picks.filter { !it.isDir }
        var done = 0
        var extracted = 0
        val failures = mutableListOf<String>()
        for (pick in picks) {
            currentCoroutineContext().ensureActive()
            val target = File(destDir, pick.path.trimStart('/'))
            if (pick.isDir) {
                target.mkdirs()
                continue
            }
            done++
            ctx.detail(trF("正在保存 %1\$s/%2\$s：%3\$s", done, files.size, pick.name))
            try {
                val parent = target.parentFile ?: throw IOException(tr("找不到原目录"))
                if (!parent.isDirectory && !parent.mkdirs()) {
                    throw IOException(trF("无法创建文件夹：%1\$s", parent.absolutePath))
                }
                var finalFile = target
                if (finalFile.exists()) {
                    val base = target.name.substringBeforeLast('.', target.name)
                    val dot = target.name.lastIndexOf('.')
                    val ext = if (dot > 0) target.name.substring(dot) else ""
                    var i = 1
                    while (finalFile.exists()) {
                        finalFile = File(parent, "$base ($i)$ext")
                        i++
                    }
                }
                val tmpDir = File(parent, ".ark-pick-${java.util.UUID.randomUUID()}").apply { mkdirs() }
                try {
                    val res = ArkeNative.archiveExtractOne(
                        archivePath = archiveFile.absolutePath,
                        entryPath = pick.path,
                        destDir = tmpDir.absolutePath,
                        password = password,
                    )
                    if (!res.ok) throw IOException(res.error ?: tr("解压失败"))
                    val produced = res.file?.let { File(it) } ?: tmpDir.listFiles()?.firstOrNull()
                        ?: throw IOException(tr("解压失败"))
                    if (!produced.renameTo(finalFile)) {
                        produced.copyTo(finalFile, overwrite = true)
                        produced.delete()
                    }
                    extracted++
                } finally {
                    runCatching { tmpDir.deleteRecursively() }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                failures += "${pick.name}：${t.message ?: t.javaClass.simpleName}"
            }
        }
        val message = if (failures.isEmpty()) {
            trF("已解压所选 %1\$s 项到「%2\$s」", extracted, destDir.name.ifEmpty { destDir.absolutePath })
        } else {
            trF("已解压 %1\$s 项，%2\$s 项失败：%3\$s", extracted, failures.size, failures.take(3).joinToString("；"))
        }
        TaskResult(message = message)
    }

    /**
     * 解压单个压缩包（供整包解压与多选批量解压共用）。
     * [destFolderName] + [flat]：解到 destParent 下名为 destFolderName 的文件夹内，不再额外套「包名」层；
     * 否则保持原行为：在 destParent 下新建「包名」文件夹后解压。
     * 返回结果消息；失败抛 IOException / TaskCancelledException。
     */
    internal suspend fun extractOne(
        entry: Entry,
        destParent: StorageNode?,
        destFolderName: String?,
        flat: Boolean,
        password: String?,
        ctx: TaskScope,
    ): String {
        val localFile = (entry.node as? LocalNode)?.file
            ?: throw IOException(tr("只能解压本机文件"))
        val parent = destParent ?: entry.node.parent() ?: throw IOException(tr("找不到压缩包所在文件夹"))
        val folderName = if (flat && !destFolderName.isNullOrBlank()) {
            NodeIo.uniqueName(parent, destFolderName)
        } else {
            NodeIo.uniqueName(parent, FileNames.archiveFolderName(entry.name))
        }
        val destNode = parent.createDirectory(folderName)
        val destFile = (destNode as? LocalNode)?.file
        if (destFile == null) {
            runCatching { destNode.delete() }
            throw IOException(tr("只能解压到本机文件夹"))
        }
        val start = ArkeNative.archiveExtractStart(localFile.absolutePath, destFile.absolutePath, password)
        if (!start.ok) {
            runCatching { destNode.delete() }
            throw IOException(start.error ?: tr("无法开始解压"))
        }
        var lastFiles = 0
        try {
            while (true) {
                delay(180)
                val status = ArkeNative.archiveExtractStatus() ?: throw IOException(tr("解压状态丢失"))
                lastFiles = status.files
                if (status.finished) {
                    if (status.error != null) throw IOException(status.error)
                    if (status.cancelled) {
                        throw TaskCancelledException(
                            trF("已取消解压（已解压的 %1\$s 个文件保留在「%2\$s」）", status.files, folderName),
                        )
                    }
                    ctx.detail(trF("已解压 %1\$s 个文件", status.files))
                    return buildString {
                        append(trF("已解压 %1\$s 个文件到「%2\$s」", status.files, folderName))
                        if (status.skippedExisting > 0) append(trF("，跳过已存在 %1\$s 项", status.skippedExisting))
                        if (status.skippedUnsafe > 0) append(trF("，跳过不安全/不支持 %1\$s 项", status.skippedUnsafe))
                    }
                }
                ctx.bytes(status.done, if (status.total > 0) status.total else null)
            }
        } catch (c: TaskCancelledException) {
            throw c
        } catch (c: CancellationException) {
            // 用户取消或服务超时：让原生线程停下并等它收尾，再报告已保留的文件数
            withContext(NonCancellable) {
                runCatching { ArkeNative.archiveExtractCancel() }
                var waited = 0
                while (waited < 5000) {
                    delay(100)
                    waited += 100
                    val status = runCatching { ArkeNative.archiveExtractStatus() }.getOrNull() ?: break
                    lastFiles = status.files
                    if (status.finished || !status.started) break
                }
            }
            throw TaskCancelledException(trF("已取消解压（已解压的 %1\$s 个文件保留在「%2\$s」）", lastFiles, folderName))
        }
    }

    /**
     * 接收外部分享进来的文件 / 纯文本，保存到 [target] 目录（重名自动加序号）。
     * 在任务中心里运行：有进度、可取消；取消时没写完的半成品删掉，已完成的保留。
     */
    fun receive(
        context: Context,
        target: ReceiveTarget,
        uris: List<Uri>,
        text: String?,
    ): TaskSpec {
        val total = uris.size + if (text != null) 1 else 0
        val title = when {
            uris.isEmpty() && text != null -> trF("接收文本到「%1\$s」", tr(target.label))
            total == 1 -> trF("接收文件到「%1\$s」", tr(target.label))
            else -> trF("接收 %1\$s 项到「%2\$s」", total, tr(target.label))
        }
        return TaskSpec(kind = TaskKind.RECEIVE, title = title) { ctx ->
            runReceive(context.applicationContext, target, uris, text, total, ctx)
        }
    }

    private suspend fun runReceive(
        context: Context,
        target: ReceiveTarget,
        uris: List<Uri>,
        text: String?,
        total: Int,
        ctx: TaskScope,
    ): TaskResult {
        if (!target.dir.isDirectory && !target.dir.mkdirs()) {
            throw IOException(trF("无法创建接收文件夹：%1\$s", target.dir.absolutePath))
        }
        val folder = LocalNode(target.dir)
        val metas = uris.map { ReceiveStore.query(context, it) }
        val knownSizes = metas.map { it.size }
        val totalBytes = if (knownSizes.isNotEmpty() && knownSizes.all { it != null }) {
            knownSizes.sumOf { it ?: 0L }
        } else {
            null
        }
        var doneBytes = 0L
        var saved = 0
        val failures = mutableListOf<String>()

        try {
            uris.forEachIndexed { i, uri ->
                val meta = metas[i]
                val label = meta.name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: tr("文件")
                val wanted = FileNames.safeReceiveName(meta.name, trF("接收文件-%1\$s", i + 1))
                val name = NodeIo.uniqueName(folder, wanted)
                val dest = File(target.dir, name)
                ctx.detail(trF("正在保存 %1\$s/%2\$s：%3\$s", i + 1, total, name))
                try {
                    val input = openUriInput(context, uri) ?: throw IOException(tr("无法读取来源"))
                    input.use { src ->
                        dest.outputStream().use { dst ->
                            val buffer = ByteArray(64 * 1024)
                            var lastReport = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = src.read(buffer)
                                if (read < 0) break
                                dst.write(buffer, 0, read)
                                doneBytes += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= 200L) {
                                    lastReport = now
                                    ctx.bytes(doneBytes, totalBytes)
                                }
                            }
                        }
                    }
                    saved++
                    ctx.bytes(doneBytes, totalBytes)
                } catch (c: CancellationException) {
                    runCatching { dest.delete() }
                    throw c
                } catch (t: Throwable) {
                    runCatching { dest.delete() }
                    failures += "$label：${t.message ?: t.javaClass.simpleName}"
                }
            }

            if (text != null) {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val name = NodeIo.uniqueName(folder, FileNames.sharedTextFileName(stamp))
                ctx.detail(trF("正在保存 %1\$s/%2\$s：%3\$s", total, total, name))
                try {
                    File(target.dir, name).writeText(text, Charsets.UTF_8)
                    saved++
                } catch (t: Throwable) {
                    failures += "$name：${t.message ?: t.javaClass.simpleName}"
                }
            }
        } catch (c: CancellationException) {
            throw TaskCancelledException(trF("已取消接收（已保存 %1\$s 项）", saved))
        }

        if (saved == 0 && failures.isNotEmpty()) {
            throw IOException(trF("接收失败：%1\$s", failures.first()))
        }
        val message = buildString {
            append(trF("已接收 %1\$s 项到「%2\$s」", saved, tr(target.label)))
            if (failures.isNotEmpty()) append(trF("，失败 %1\$s 项", failures.size))
            if (!target.isPublic) append(tr("（未授权所有文件访问，已存到应用专属目录）"))
        }
        return TaskResult(message = message)
    }

    private fun openUriInput(context: Context, uri: Uri): InputStream? =
        if (uri.scheme.equals("file", ignoreCase = true)) {
            uri.path?.let { File(it).inputStream() }
        } else {
            context.contentResolver.openInputStream(uri)
        }
}
