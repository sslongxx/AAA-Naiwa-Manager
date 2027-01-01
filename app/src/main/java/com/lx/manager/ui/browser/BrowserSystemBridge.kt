package com.lx.manager.ui.browser

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewModelScope
import com.lx.manager.core.files.FileKind
import com.lx.manager.core.files.FileNames
import com.lx.manager.core.files.fileKindOf
import com.lx.manager.core.intent.ContentPath
import com.lx.manager.core.intent.FolderShortcut
import com.lx.manager.core.intent.ReceiveStore
import com.lx.manager.core.intent.SearchShortcut
import com.lx.manager.core.intent.SystemRequest
import com.lx.manager.core.storage.AllFilesAccess
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.SafNode
import com.lx.manager.core.task.TaskOperations
import java.io.File
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

// ───────────── 系统入口（分享接收 / 用 Arke 打开 / 固定到桌面） ─────────────

/** 处理从外部应用或桌面快捷方式进入 Arke 的请求。 */
internal fun BrowserViewModel.handleSystemRequest(request: SystemRequest) {
    when (request) {
        is SystemRequest.OpenFolder -> viewModelScope.launch { openFolderPath(request.path) }
        is SystemRequest.OpenUri -> viewModelScope.launch { openExternalUri(request.uri) }
        is SystemRequest.Receive -> receiveShared(request.uris, request.text)
        is SystemRequest.OpenSearch -> openQuickSearch(request.query)
    }
}

/** 从桌面 / 长按图标快捷方式进入全盘搜索（清空旧搜索状态，带关键词则立即搜）。 */
internal fun BrowserViewModel.openQuickSearch(rawQuery: String?) {
    val paneId = activePaneId()
    val rt = pane(paneId)
    stopSearchJobs(rt)
    rt.state.update {
        it.copy(
            searchOpen = true,
            searchGlobal = true,
            recursive = false,
            query = "",
            visibleEntries = it.entries,
            similarCount = 0,
            searchHits = emptyList(),
            searchRunning = false,
            searchScanned = 0,
            searchMatched = 0,
            searchErrors = 0,
            searchTruncated = false,
            searchFromSaf = false,
            selectedKeys = emptySet(),
            selectionAnchorKey = null,
        )
    }
    pollIndexStatus()
    val clean = SearchShortcut.normalizeShortcutQuery(rawQuery)
    if (clean != null) {
        setQuery(paneId, clean)
    }
    _systemEvents.trySend(SystemUiEvent.ShowSearch)
}

/** 把搜索固定成桌面图标：query 为空固定「全盘搜索」入口，非空固定带关键词的搜索。 */
internal fun BrowserViewModel.pinSearchToDesktop(query: String?) {
    val clean = SearchShortcut.normalizeShortcutQuery(query)
    val label = clean ?: tr("全盘搜索")
    val ok = SearchShortcut.requestPin(getApplication(), clean, label)
    postMessage(
        if (ok) trF("已请求创建「%1\$s」的桌面快捷方式，请在桌面确认", FileNames.shortcutLabel(label))
        else tr("当前桌面不支持固定快捷方式"),
    )
}

/** 把当前文件夹固定为桌面快捷方式（仅本机文件夹，授权文件夹暂不支持）。 */
internal fun BrowserViewModel.pinCurrentFolderToDesktop() {
    val place = currentFolder()
    if (place == null) {
        postMessage(tr("请先进入一个文件夹"))
        return
    }
    val node = place.node as? LocalNode
    if (node == null) {
        postMessage(tr("授权文件夹暂不支持固定到桌面，只能固定本机文件夹"))
        return
    }
    val label = place.displayName
    val ok = FolderShortcut.requestPin(getApplication(), node.file, label)
    postMessage(
        if (ok) trF("已请求创建「%1\$s」的桌面快捷方式，请在桌面确认", FileNames.shortcutLabel(label))
        else tr("当前桌面不支持固定快捷方式"),
    )
}

internal fun BrowserViewModel.postMessage(text: String) {
    _state.update { it.copy(message = text, canUndo = false) }
}

internal suspend fun BrowserViewModel.openFolderPath(path: String) {
    val error = jumpToPath(activePaneId(), path)
    if (error == null) {
        _systemEvents.trySend(SystemUiEvent.ShowFolder(path))
    } else {
        postMessage(error)
    }
}

internal fun BrowserViewModel.receiveShared(uris: List<Uri>, text: String?) {
    val app = getApplication<Application>()
    val target = ReceiveStore.resolve(app)
    val what = if (uris.isEmpty()) tr("文本") else trF("%1\$s 个文件", uris.size)
    taskManager.submit(TaskOperations.receive(app, target, uris, text))
    postMessage(trF("正在接收%1\$s到「%2\$s」，进度见通知或「任务」", what, tr(target.label)))
}

internal suspend fun BrowserViewModel.openExternalUri(uri: Uri) {
    val app = getApplication<Application>()
    when (uri.scheme?.lowercase()) {
        "file" -> openLocalFile(uri.path)
        "content" -> openContentUri(app, uri)
        else -> postMessage(trF("不支持的文件地址：%1\$s", uri))
    }
}

/** `file://` 路径：目录直接跳转；能预览的文件直接预览；其他类型定位到所在文件夹。 */
internal suspend fun BrowserViewModel.openLocalFile(path: String?) {
    val file = path?.let { File(it) }
    if (file == null || !file.exists()) {
        postMessage(tr("找不到要打开的文件"))
        return
    }
    if (file.isDirectory) {
        openFolderPath(file.absolutePath)
        return
    }
    if (fileKindOf(file.name) == FileKind.UNKNOWN) {
        val parent = file.parentFile
        if (parent != null && parent.isDirectory) {
            val error = jumpToPath(activePaneId(), parent.absolutePath)
            if (error == null) {
                _systemEvents.trySend(SystemUiEvent.ShowFolder(parent.absolutePath))
                postMessage(trF("已定位到「%1\$s」所在文件夹（暂不支持预览此类型）", file.name))
            } else {
                postMessage(error)
            }
        } else {
            postMessage(trF("暂不支持预览此类型：%1\$s", file.name))
        }
        return
    }
    if (!file.canRead() && !AllFilesAccess.isGranted(getApplication())) {
        postMessage(tr("没有读取权限，请先授予「所有文件访问」"))
        return
    }
    // 先把当前栏切到文件所在目录：关掉预览后直接停在这个文件旁边
    file.parentFile?.takeIf { it.isDirectory }?.let { parent ->
        val error = jumpToPath(activePaneId(), parent.absolutePath)
        if (error == null) _systemEvents.trySend(SystemUiEvent.ShowFolder(parent.absolutePath))
    }
    _systemEvents.trySend(SystemUiEvent.ShowPreview(Entry(LocalNode(file))))
}

/**
 * `content://` 外部文件：能预览的类型直接用单文件 SAF 节点打开（只读流，不复制）；
 * 不能预览的类型交给任务中心保存到接收目录，之后可在 Arke 里再用其他应用打开。
 */
internal suspend fun BrowserViewModel.openContentUri(app: Application, uri: Uri) {
    // 能还原成本机路径的内容地址：目录直接进入，文件按本机文件打开（关闭预览后停在所在目录）
    ContentPath.resolve(app, uri)?.let { local ->
        if (local.isDirectory) {
            openFolderPath(local.absolutePath)
            return
        }
        if (local.isFile) {
            openLocalFile(local.absolutePath)
            return
        }
    }
    val meta = ReceiveStore.query(app, uri)
    if (meta.isDirectory) {
        postMessage(tr("暂不支持直接打开外部文件夹"))
        return
    }
    val displayName = meta.name?.takeIf { it.isNotBlank() } ?: tr("外部文件")
    if (fileKindOf(displayName) == FileKind.UNKNOWN) {
        val target = ReceiveStore.resolve(app)
        taskManager.submit(TaskOperations.receive(app, target, listOf(uri), null))
        postMessage(trF("暂不支持预览此类型，正在保存到「%1\$s」", tr(target.label)))
        return
    }
    val doc = runCatching { DocumentFile.fromSingleUri(app, uri) }.getOrNull()
    if (doc == null || !doc.exists()) {
        postMessage(tr("无法读取要打开的文件"))
        return
    }
    val node = SafNode(app, doc, uri, emptyList())
    _systemEvents.trySend(SystemUiEvent.ShowPreview(Entry(node, name = displayName)))
}
