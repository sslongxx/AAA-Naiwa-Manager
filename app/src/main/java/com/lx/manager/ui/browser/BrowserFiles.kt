package com.lx.manager.ui.browser

import android.app.Application
import android.text.format.Formatter
import androidx.lifecycle.viewModelScope
import com.lx.manager.core.files.RenamePlan
import com.lx.manager.core.files.ArchiveCompressRequest
import com.lx.manager.core.files.ArchiveCreator
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.NodeIo
import com.lx.manager.core.storage.Place
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.core.task.TaskFinished
import com.lx.manager.core.task.TaskKind
import com.lx.manager.core.task.TaskResult
import com.lx.manager.core.task.TaskOperations
import com.lx.manager.core.task.TaskCancelledException
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.core.task.TaskSpec
import com.lx.manager.core.task.UndoOp
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

/** 撤销栈最多保留的步数。 */
private const val UNDO_LIMIT = 20

// ───────────── 文件操作 ─────────────

internal fun BrowserViewModel.createFolder(rawName: String) {
    val paneId = activePaneId()
    val folder = currentFolder(paneId) ?: return
    NodeIo.validateFileName(rawName)?.let { msg ->
        _state.update { it.copy(message = msg, canUndo = false) }
        return
    }
    launchBusy(tr("正在新建文件夹")) {
        val created = repo.createFolder(folder, rawName)
        lastUndo = UndoOp.CreateFolder(created)
        trF("已创建文件夹「%1\$s」", created.name)
    }
}

internal fun BrowserViewModel.createFile(rawName: String) {
    val paneId = activePaneId()
    val folder = currentFolder(paneId) ?: return
    NodeIo.validateFileName(rawName)?.let { msg ->
        _state.update { it.copy(message = msg, canUndo = false) }
        return
    }
    launchBusy(tr("正在新建文件")) {
        val created = repo.createFile(folder, rawName)
        lastUndo = UndoOp.CreateFile(created)
        trF("已创建文件「%1\$s」", created.name)
    }
}

internal fun BrowserViewModel.rename(entry: Entry, rawName: String) {
    NodeIo.validateFileName(rawName)?.let { msg ->
        _state.update { it.copy(message = msg, canUndo = false) }
        return
    }
    launchBusy(tr("正在重命名")) {
        val after = repo.rename(entry, rawName)
        pane(activePaneId()).state.update { it.copy(selectedKeys = emptySet(), selectionAnchorKey = null) }
        if (after.name == entry.name) {
            tr("名称没有变化")
        } else {
            lastUndo = UndoOp.Rename(after, entry.name)
            trF("已重命名为「%1\$s」", after.name)
        }
    }
}

/** 批量重命名：按对话框生成的计划执行。 */
internal fun BrowserViewModel.batchRename(plan: RenamePlan) {
    if (plan.error != null) {
        _state.update { it.copy(message = plan.error, canUndo = false) }
        return
    }
    if (plan.changedCount == 0) {
        _state.update { it.copy(message = tr("名称没有变化"), canUndo = false) }
        return
    }
    launchBusy(tr("正在批量重命名")) {
        val outcome = repo.batchRename(plan.previews)
        pane(activePaneId()).state.update { it.copy(selectedKeys = emptySet(), selectionAnchorKey = null) }
        buildString {
            append(trF("已重命名 %1\$s 项", outcome.renamed))
            if (outcome.failed.isNotEmpty()) {
                append(trF("，%1\$s 项失败：%2\$s", outcome.failed.size, outcome.failed.first()))
            }
        }
    }
}

internal fun BrowserViewModel.deleteSelected() {
    deleteEntries(selectedEntries(), clearPaneId = activePaneId())
}

/**
 * 删除任意条目列表（浏览器多选与分类页多选共用）。
 * 网络位置没有回收站：删除是永久的，单独走永久删除任务（不可撤销）。
 */
internal fun BrowserViewModel.deleteEntries(entries: List<Entry>, clearPaneId: Int? = null) {
    if (entries.isEmpty()) return
    // 网络位置没有回收站：删除是永久的，单独走永久删除任务（不可撤销）
    val (remoteEntries, localEntries) = entries.partition { it.node is RemoteNode }
    if (remoteEntries.isNotEmpty()) {
        submitTask(
            TaskSpec(
                kind = TaskKind.DELETE,
                title = trF("永久删除（%1\$s 项）", remoteEntries.size),
            ) { ctx ->
                var deleted = 0
                val failures = mutableListOf<String>()
                for ((index, entry) in remoteEntries.withIndex()) {
                    coroutineContext.ensureActive()
                    ctx.detail("${index + 1}/${remoteEntries.size}：${entry.name}")
                    try {
                        entry.node.delete()
                        deleted++
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        failures += "${entry.name}：${t.message ?: t.javaClass.simpleName}"
                    }
                }
                val message = when {
                    deleted == 0 -> trF("删除失败：%1\$s", failures.firstOrNull()  ?: "未知原因")
                    failures.isNotEmpty() ->
                        trF("已永久删除 %1\$s 项，%2\$s 项失败：%3\$s", deleted, failures.size, failures.first())
                    else -> trF("已永久删除 %1\$s 项", deleted)
                }
                TaskResult(message = message, clearSelectionPaneId = clearPaneId)
            },
        )
        if (localEntries.isEmpty()) return
    }
    val trashEntries = if (remoteEntries.isEmpty()) entries else localEntries
    submitTask(
        TaskSpec(
            kind = TaskKind.TRASH,
            title = trF("移到回收站（%1\$s 项）", trashEntries.size),
        ) { ctx ->
            val outcome = repo.moveToTrash(
                entries = trashEntries,
                onProgress = { detail -> ctx.detail(detail) },
                onBytes = { done, total -> ctx.bytes(done, total) },
            )
            val message = when {
                outcome.moved == 0 -> trF("删除失败：%1\$s", outcome.failed.firstOrNull()  ?: "未知原因")
                outcome.failed.isNotEmpty() ->
                    trF("已把 %1\$s 项移入回收站，%2\$s 项失败：%3\$s", outcome.moved, outcome.failed.size, outcome.failed.first())
                else -> trF("已把 %1\$s 项移入回收站，点「撤销」可立即还原", outcome.moved)
            }
            TaskResult(
                message = message,
                undo = if (outcome.movedIds.isNotEmpty()) UndoOp.Trash(outcome.movedIds) else null,
                clearSelectionPaneId = clearPaneId,
            )
        },
    )
}

internal fun BrowserViewModel.copySelected() = markClipboard(move = false)

internal fun BrowserViewModel.moveSelected() = markClipboard(move = true)

/** 把选中的文件/文件夹压缩为指定格式放到当前（活动栏的）文件夹。 */
internal fun BrowserViewModel.compressSelected(request: ArchiveCompressRequest) {
    val folder = currentFolder(activePaneId()) ?: return
    compressEntries(selectedEntries(), request, destFolder = folder, clearPaneId = activePaneId())
}

/** 压缩任意条目列表到指定文件夹（浏览器多选与分类页多选共用）。 */
internal fun BrowserViewModel.compressEntries(
    entries: List<Entry>,
    request: ArchiveCompressRequest,
    destFolder: Place.Folder,
    clearPaneId: Int? = null,
) {
    if (entries.isEmpty()) return
    submitTask(
        TaskSpec(
            kind = TaskKind.COMPRESS,
            title = trF("压缩为 %1\$s（%2\$s 项）", tr(request.format.label), entries.size),
        ) { ctx ->
            val outcome = ArchiveCreator.create(entries, destFolder.node, request) { done, total ->
                ctx.bytes(done, total)
            }
            val message = buildString {
                if (outcome.partCount > 1) {
                    append(trF("已创建分卷「%1\$s」等 %2\$s 个文件", outcome.firstName, outcome.partCount))
                } else {
                    append(trF("已创建压缩包「%1\$s」", outcome.firstName))
                }
                append(trF("：%1\$s 个文件", outcome.fileCount))
                if (outcome.dirCount > 0) append(trF("、%1\$s 个文件夹", outcome.dirCount))
                if (outcome.sourceBytes > 0) {
                    append(trF("，原始 %1\$s", Formatter.formatShortFileSize(getApplication(), outcome.sourceBytes)))
                }
            }
            TaskResult(
                message = message,
                undo = if (outcome.files.isNotEmpty()) UndoOp.Zip(outcome.files.first(), outcome.files.drop(1)) else null,
                clearSelectionPaneId = clearPaneId,
            )
        },
    )
}

/**
 * 批量解压选中的本机压缩包（多选栏「解压」）。
 * 目标：当前目录（每包一个同名文件夹）/ 当前目录下的指定文件夹（flat）/ 另一栏当前目录；
 * 「解压后删除源文件」= 解压成功后把源压缩包移入回收站。
 */
internal fun BrowserViewModel.extractSelected(
    paneId: Int,
    targets: List<Entry>,
    options: ExtractOptions,
) {
    if (targets.isEmpty()) return
    // 浏览器来源：解到当前栏所在文件夹；分类页来源：当前栏不在本机文件夹上时落到压缩包所在目录
    val folder = currentFolder(paneId)?.node as? LocalNode
        ?: (targets.first().node as? LocalNode)?.file?.parentFile?.let { LocalNode(it) }
        ?: run {
            _state.update { it.copy(message = tr("没有可用的本机目标目录，无法解压"), canUndo = false) }
            return
        }
    val destParent: StorageNode = if (options.useOtherPane) {
        val otherId = otherPaneOf(paneId)
        val other = otherId?.let { currentFolder(it)?.node as? LocalNode }
        if (other == null) {
            _state.update { it.copy(message = tr("另一栏当前不在本机文件夹上，无法解压过去"), canUndo = false) }
            return
        }
        other
    } else {
        folder
    }
    val title = if (targets.size == 1) trF("解压「%1\$s」", targets.first().name) else trF("解压 %1\$s 个压缩包", targets.size)
    submitTask(
        TaskSpec(
            kind = TaskKind.EXTRACT,
            title = title,
        ) { ctx ->
            var extractedFiles = 0
            val okNames = mutableListOf<String>()
            val failed = mutableListOf<String>()
            for (entry in targets) {
                try {
                    val message = TaskOperations.extractOne(
                        entry = entry,
                        destParent = destParent,
                        destFolderName = if (options.useCustomFolder && !options.useOtherPane) options.folderName else null,
                        flat = options.useCustomFolder && !options.useOtherPane,
                        password = null,
                        ctx = ctx,
                    )
                    okNames += entry.name
                    extractedFiles += Regex("\\d+").find(message.take(40))?.value?.toIntOrNull() ?: 0
                } catch (e: TaskCancelledException) {
                    throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed += "${entry.name}：${e.message ?: "解压失败"}"
                }
            }
            if (okNames.isEmpty()) {
                throw IOException(failed.firstOrNull() ?: tr("解压失败"))
            }
            if (options.moveToTrashAfter && failed.isEmpty()) {
                val outcome = repo.moveToTrash(targets, onProgress = { progress ->
                    ctx.detail(progress)
                })
                if (outcome.moved > 0) ctx.detail(tr("源压缩包已移入回收站"))
            }
            val message = buildString {
                append(tr("已解压 "))
                append(extractedFiles)
                append(tr(" 个文件"))
                if (okNames.size == 1) append("（${okNames.first()}）") else append(trF("（%1\$s 个压缩包）", okNames.size))
                if (options.moveToTrashAfter && failed.isEmpty()) append(tr("，源文件已移入回收站"))
                if (failed.isNotEmpty()) {
                    append(trF("；%1\$s 个失败：", failed.size))
                    append(failed.take(3).joinToString("；"))
                    if (failed.size > 3) append(tr(" 等"))
                }
            }
            TaskResult(
                message = message,
                clearSelectionPaneId = paneId,
            )
        },
    )
}

/** 双栏：把活动栏选中的项复制到另一栏当前文件夹。 */
internal fun BrowserViewModel.copySelectedToOtherPane() = transferSelectedToOther(move = false)

/** 双栏：把活动栏选中的项移动到另一栏当前文件夹。 */
internal fun BrowserViewModel.moveSelectedToOtherPane() = transferSelectedToOther(move = true)

internal fun BrowserViewModel.transferSelectedToOther(move: Boolean) {
    val otherId = otherPaneOrNull()
    val entries = selectedEntries()
    if (entries.isEmpty()) return
    if (otherId == null) {
        _state.update { it.copy(message = tr("请先打开双栏模式"), canUndo = false) }
        return
    }
    val folder = currentFolder(otherId)
    if (folder == null) {
        _state.update { it.copy(message = tr("另一栏还没进入文件夹，先点开一个位置"), canUndo = false) }
        return
    }
    pasteInto(otherId, Clipboard(entries, move))
}

internal fun BrowserViewModel.markClipboard(move: Boolean) {
    markClipboardEntries(selectedEntries(), move)
    pane(activePaneId()).state.update { it.copy(selectedKeys = emptySet(), selectionAnchorKey = null) }
}

/** 把任意条目列表标记到剪贴板（浏览器多选与分类页多选共用）；浏览器调用方随后清空本栏选择态。 */
internal fun BrowserViewModel.markClipboardEntries(entries: List<Entry>, move: Boolean) {
    if (entries.isEmpty()) return
    lastUndo = null
    _state.update {
        it.copy(
            clipboard = Clipboard(entries, move),
            canUndo = false,
            message = if (move) {
                trF("已标记 %1\$s 项，进入目标文件夹后点「粘贴到此」", entries.size)
            } else {
                trF("已复制 %1\$s 项，进入目标文件夹后点「粘贴到此」", entries.size)
            },
        )
    }
}

internal fun BrowserViewModel.clearClipboard() {
    _state.update { it.copy(clipboard = null) }
}

internal fun BrowserViewModel.paste() {
    val clip = _state.value.clipboard ?: return
    pasteInto(activePaneId(), clip)
}

/** 把剪贴板内容粘贴到指定栏的当前文件夹（另一栏也可以是目标）。 */
internal fun BrowserViewModel.pasteInto(paneId: Int, clip: Clipboard) {
    val folder = currentFolder(paneId)
    if (folder == null) {
        lastUndo = null
        _state.update {
            it.copy(
                message = tr("请先在这个栏进入目标文件夹再粘贴"),
                clipboard = if (clip === _state.value.clipboard) null else it.clipboard,
                canUndo = false,
            )
        }
        return
    }
    val destLabel = pane(paneId).state.value.placeName
    val verb = if (clip.move) tr("移动") else tr("复制")
    submitTask(
        TaskSpec(
            kind = if (clip.move) TaskKind.MOVE else TaskKind.COPY,
            title = trF("%1\$s %2\$s 项到「%3\$s」", verb, clip.entries.size, destLabel),
        ) { ctx ->
            val outcome = repo.paste(
                entries = clip.entries,
                dest = folder.node,
                move = clip.move,
                onProgress = { detail -> ctx.detail(detail) },
                onBytes = { done, total -> ctx.bytes(done, total) },
                onConflict = { entry, existing, index, total ->
                    ctx.conflict(entry.name, existing.isDirectory, index, total, clip.move)
                },
            )
            val message = buildString {
                append(if (outcome.cancelled) tr("已取消，") else "")
                append(trF("已%1\$s %2\$s 项", verb, outcome.created.size))
                if (outcome.skipped > 0) append(trF("，跳过 %1\$s 项", outcome.skipped))
                if (outcome.failures.isNotEmpty()) {
                    append(trF("，%1\$s 项失败：%2\$s", outcome.failures.size, outcome.failures.first()))
                }
            }
            TaskResult(
                message = message,
                undo = if (outcome.created.isNotEmpty()) UndoOp.Paste(outcome.created, clip.move) else null,
                clearClipboardId = if (!outcome.cancelled) clip.id else null,
            )
        },
    )
}

// ───────────── 任务中心联动 ─────────────

/** 把耗时操作交给应用级任务中心：界面不阻塞，切后台/锁屏后由前台服务继续跑。 */
internal fun BrowserViewModel.submitTask(spec: TaskSpec) {
    lastUndo = null
    _state.update { it.copy(message = null, canUndo = false) }
    taskManager.submit(spec)
}

/** 任务在主线程结束时收到：更新提示 / 撤销 / 剪贴板与选中状态，并刷新当前标签页。 */
internal fun BrowserViewModel.onTaskFinished(event: TaskFinished) {
    if (event.undo != null) {
        lastUndo = event.undo
        pushUndo(event.undo)
    }
    if (event.clearClipboardId != null && _state.value.clipboard?.id == event.clearClipboardId) {
        _state.update { it.copy(clipboard = null) }
    }
    val clearPane = event.clearSelectionPaneId
    if (clearPane != null && panes.containsKey(clearPane)) {
        pane(clearPane).state.update { it.copy(selectedKeys = emptySet(), selectionAnchorKey = null) }
    }
    // 只有本次任务本身留下撤销凭据时才显示「撤销」，避免拿旧操作的撤销去配新消息
    _state.update { it.copy(message = event.message, canUndo = event.undo != null && lastUndo != null) }
    refreshActiveTab()
}

/** 撤销最近一次操作（删除/重命名/新建文件夹/粘贴/压缩）。 */
internal fun BrowserViewModel.undoLast() {
    val op = undoStack.lastOrNull() ?: return
    undoStack.removeLast()
    _state.update { it.copy(canUndo = false, undoDepth = undoStack.size) }
    when (op) {
        is UndoOp.Trash -> launchBusy(tr("正在撤销"), chainUndo = true) {
            val outcome = repo.restoreTrashMany(op.ids)
            when {
                outcome.restored == op.ids.size -> trF("已撤销：还原 %1\$s 项", outcome.restored)
                outcome.restored > 0 ->
                    trF("已还原 %1\$s 项，%2\$s 项未能还原：%3\$s", outcome.restored, outcome.failed.size, outcome.failed.firstOrNull().orEmpty())

                else -> trF("未能撤销：%1\$s", outcome.failed.firstOrNull()  ?: "原位置已不可写")
            }
        }

        is UndoOp.Rename -> launchBusy(tr("正在撤销"), chainUndo = true) {
            try {
                repo.renameNode(op.nodeAfter, op.oldName)
                trF("已撤销重命名，改回「%1\$s」", op.oldName)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                throw IllegalStateException(trF("无法撤销：%1\$s", t.message  ?: "重命名失败"))
            }
        }

        is UndoOp.CreateFolder -> launchBusy(tr("正在撤销"), chainUndo = true) {
            if (repo.deleteIfEmpty(op.node)) {
                trF("已撤销：删除了新建的文件夹「%1\$s」", op.node.name)
            } else {
                throw IllegalStateException(trF("无法撤销：「%1\$s」里已有内容", op.node.name))
            }
        }

        is UndoOp.CreateFile -> launchBusy(tr("正在撤销"), chainUndo = true) {
            if (repo.deleteNewFile(op.node)) {
                trF("已撤销：删除了新建的文件「%1\$s」", op.node.name)
            } else {
                throw IllegalStateException(tr("无法撤销：文件已不存在或无法删除"))
            }
        }

        is UndoOp.Zip -> launchBusy(tr("正在撤销"), chainUndo = true) {
            val all = listOf(op.node) + op.extras
            val failed = all.filter { it.exists() && !it.delete() }
            if (failed.isEmpty()) {
                if (all.size > 1) trF("已撤销：删除了 %1\$s 个分卷文件", all.size) else trF("已撤销：删除了压缩包「%1\$s」", op.node.name)
            } else {
                throw IllegalStateException(tr("无法撤销：压缩包已不存在或无法删除"))
            }
        }

        is UndoOp.Paste -> launchBusy(tr("正在撤销"), chainUndo = true) {
            val outcome = repo.undoPaste(
                created = op.created,
                move = op.move,
                onProgress = { detail -> busyProgress(trF("撤销 %1\$s", detail)) },
                onBytes = { done, total -> busyBytes(done, total) },
            )
            when {
                outcome.failed.isEmpty() && op.move -> trF("已撤销：把 %1\$s 项移回原处", outcome.reverted)
                outcome.failed.isEmpty() -> trF("已撤销：删除了 %1\$s 项新复制的项目", outcome.reverted)
                else -> trF("已撤销 %1\$s 项，%2\$s 项失败：%3\$s", outcome.reverted, outcome.failed.size, outcome.failed.first())
            }
        }
    }
}

/** 记一步可撤销操作：压入撤销栈并刷新步数（超过上限时丢弃最早的一步）。 */
internal fun BrowserViewModel.pushUndo(op: UndoOp) {
    undoStack.addLast(op)
    while (undoStack.size > UNDO_LIMIT) undoStack.removeFirst()
    _state.update { it.copy(undoDepth = undoStack.size) }
}

internal fun BrowserViewModel.cancelBusy() {
    busyJob?.cancel()
}

internal fun BrowserViewModel.consumeMessage() {
    _state.update { it.copy(message = null, canUndo = false) }
}

internal fun BrowserViewModel.busyProgress(detail: String) {
    _state.update { s ->
        val busy = s.busy ?: return@update s
        s.copy(busy = busy.copy(detail = detail, progress = null))
    }
}

/** 跨卷复制/压缩时更新字节进度（有总大小时显示百分比，否则只显示已处理量）。 */
internal fun BrowserViewModel.busyBytes(done: Long, total: Long?) {
    _state.update { s ->
        val busy = s.busy ?: return@update s
        val app = getApplication<Application>()
        val detail = if (total != null && total > 0) {
            val pct = ((done.toDouble() / total) * 100).toInt().coerceIn(0, 100)
            "${Formatter.formatShortFileSize(app, done)} / ${Formatter.formatShortFileSize(app, total)} · $pct%"
        } else {
            trF("已处理 %1\$s", Formatter.formatShortFileSize(app, done))
        }
        val fraction = if (total != null && total > 0) {
            (done.toFloat() / total).coerceIn(0f, 1f)
        } else {
            busy.progress
        }
        s.copy(busy = busy.copy(detail = detail, progress = fraction))
    }
}

/** 跑一个带进度弹窗的操作：完成后刷新当前标签页可见的栏，并把结果通过 Snackbar 报出来。
 *  [chainUndo] 用于撤销操作本身：完成后若撤销栈里还有更早的步骤，提示条上继续给「撤销」按钮。 */
internal fun BrowserViewModel.launchBusy(title: String, chainUndo: Boolean = false, block: suspend () -> String) {
    busyJob = viewModelScope.launch {
        lastUndo = null
        _state.update {
            it.copy(busy = BusyState(title), message = null, canUndo = false)
        }
        try {
            val done = block()
            lastUndo?.let { pushUndo(it) }
            _state.update {
                it.copy(
                    busy = null,
                    message = done,
                    canUndo = lastUndo != null || (chainUndo && undoStack.isNotEmpty()),
                )
            }
            refreshActiveTab()
        } catch (c: CancellationException) {
            lastUndo = null
            _state.update { it.copy(busy = null, message = tr("操作已取消"), canUndo = false) }
            refreshActiveTab()
        } catch (t: Throwable) {
            lastUndo = null
            val reason = t.message ?: t.javaClass.simpleName
            val text = if (t is IOException || t is IllegalStateException || t is IllegalArgumentException) {
                reason
            } else {
                trF("操作失败：%1\$s", reason)
            }
            _state.update { it.copy(busy = null, message = text, canUndo = false) }
            refreshActiveTab()
        }
    }
}
