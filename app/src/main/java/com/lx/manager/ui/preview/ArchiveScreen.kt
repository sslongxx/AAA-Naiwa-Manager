package com.lx.manager.ui.preview

import android.net.Uri
import android.provider.OpenableColumns
import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.files.ArchiveChild
import com.lx.manager.core.files.FileNames
import com.lx.manager.core.files.archiveChildren
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.core.task.TaskManager
import com.lx.manager.core.task.TaskOperations
import com.lx.manager.nativebridge.ArkeNative
import com.lx.manager.nativebridge.NativeArchiveListing
import com.lx.manager.nativebridge.NativeExtractOne
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeDialog
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeTextButton
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.lx.manager.core.i18n.trF

private const val ARCHIVE_MAX_ITEMS = 20_000
private const val MAX_SAF_ARCHIVE_BYTES = 64L * 1024 * 1024
private const val MAX_INNER_PREVIEW_BYTES = 128L * 1024 * 1024

/** 等待用户输入的密码：确认后执行 [onConfirm]，取消只关闭对话框。 */
private data class PasswordRequest(
    val message: String?,
    val initial: String,
    val onConfirm: (String) -> Unit,
)

private suspend fun extractInnerFile(
    archiveFile: File,
    child: ArchiveChild,
    password: String?,
    context: android.content.Context,
): Pair<NativeExtractOne, File> {
    val dir = File(context.cacheDir, "archive-preview/${UUID.randomUUID()}").apply { mkdirs() }
    val result = withContext(Dispatchers.IO) {
        ArkeNative.archiveExtractOne(
            archivePath = archiveFile.absolutePath,
            entryPath = child.path,
            destDir = dir.absolutePath,
            password = if (child.encrypted) password else null,
        )
    }
    return result to dir
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArchiveScreen(entry: Entry, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val localFile = remember(entry.node.key) { (entry.node as? LocalNode)?.file }
    val remoteNode = remember(entry.node.key) { entry.node as? RemoteNode }

    var safFile by remember(entry.node.key) { mutableStateOf<File?>(null) }
    var remoteFile by remember(entry.node.key) { mutableStateOf<File?>(null) }
    var loading by remember(entry.node.key) { mutableStateOf(true) }
    var listing by remember(entry.node.key) { mutableStateOf<NativeArchiveListing?>(null) }
    var currentPath by remember(entry.node.key) { mutableStateOf("") }
    var password by remember(entry.node.key) { mutableStateOf<String?>(null) }
    var passwordDialog by remember { mutableStateOf<PasswordRequest?>(null) }
    var previewEntry by remember { mutableStateOf<Entry?>(null) }
    var tempDir by remember { mutableStateOf<File?>(null) }
    var innerBusy by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var rowMenuPath by remember { mutableStateOf<String?>(null) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var renameChild by remember { mutableStateOf<ArchiveChild?>(null) }
    var deleteChild by remember { mutableStateOf<ArchiveChild?>(null) }
    var folderPicker by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { tempDir?.deleteRecursively() }
            runCatching { safFile?.parentFile?.deleteRecursively() }
        }
    }

    fun promptPassword(message: String?, initial: String, onConfirm: (String) -> Unit) {
        passwordDialog = PasswordRequest(message, initial, onConfirm)
    }

    suspend fun loadListing(pwd: String?) {
        loading = true
        var createdSaf: File? = null
        var fetchedRemote: File? = null
        val result = withContext(Dispatchers.IO) {
            val local = localFile
            val remote = remoteNode
            if (local != null) {
                ArkeNative.archiveEntriesPath(local.absolutePath, ARCHIVE_MAX_ITEMS, pwd)
            } else if (remote != null) {
                // 网络位置上的压缩包：先取到本机缓存（按修改时间 / 大小复用）再列目录
                val cached = runCatching { remote.cachedFile() }.getOrNull()
                if (cached == null) {
                    NativeArchiveListing(error = tr("无法下载远程压缩包到本机缓存"), errorCode = "other")
                } else {
                    fetchedRemote = cached
                    ArkeNative.archiveEntriesPath(cached.absolutePath, ARCHIVE_MAX_ITEMS, pwd)
                }
            } else {
                val size = entry.sizeBytes
                if (size != null && size > MAX_SAF_ARCHIVE_BYTES) {
                    NativeArchiveListing(
                        error = tr("SAF 压缩包超过 64 MB，请先复制到本机目录再浏览"),
                        errorCode = "other",
                    )
                } else {
                    // 边读边写到缓存文件，不把整个压缩包读进内存（SAF 回来的是字节流，最大 64 MB）。
                    val dir = File(context.cacheDir, "archive-saf/${UUID.randomUUID()}").apply { mkdirs() }
                    val file = File(dir, FileNames.safeReceiveName(entry.name, "archive.bin"))
                    val copied = runCatching {
                        val input = entry.node.openInput() ?: error(tr("无法打开文件"))
                        input.use { src ->
                            file.outputStream().buffered(256 * 1024).use { dst ->
                                val buffer = ByteArray(256 * 1024)
                                while (true) {
                                    val read = src.read(buffer)
                                    if (read < 0) break
                                    dst.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                    if (copied.isFailure) {
                        dir.deleteRecursively()
                        NativeArchiveListing(error = trF("无法复制压缩包到缓存：%1\$s", copied.exceptionOrNull()?.message  ?: "读取失败"), errorCode = "other")
                    } else {
                        createdSaf = file
                        ArkeNative.archiveEntriesPath(file.absolutePath, ARCHIVE_MAX_ITEMS, pwd)
                    }
                }
            }
        }
        if (createdSaf != null) {
            safFile?.parentFile?.deleteRecursively()
            safFile = createdSaf
        }
        if (fetchedRemote != null) remoteFile = fetchedRemote
        listing = result
        loading = false
        if (result.ok) {
            password = pwd
        } else if (result.errorCode == "encrypted" || result.errorCode == "wrong_password") {
            val wrong = result.errorCode == "wrong_password"
            promptPassword(
                message = if (wrong) tr("密码不正确，请重试") else result.error,
                initial = if (wrong) "" else pwd.orEmpty(),
            ) { next -> scope.launch { loadListing(next) } }
        }
    }

    LaunchedEffect(entry.node.key) { loadListing(null) }

    fun currentArchiveFile(): File? = localFile ?: remoteFile ?: safFile

    fun startExtractNow(destParent: StorageNode?, pwd: String?) {
        if (localFile == null) {
            val message = if (remoteNode != null) {
                tr("远程压缩包暂不支持直接解压，请先下载到本机目录")
            } else {
                tr("SAF 压缩包请先复制到本机目录再解压")
            }
            scope.launch { snackbar.showSnackbar(message) }
            return
        }
        TaskManager.get(context).submit(TaskOperations.extract(entry, destParent, pwd))
        scope.launch { snackbar.showSnackbar(tr("已开始解压，进度见通知或「任务」")) }
    }

    fun startExtract(destParent: StorageNode?) {
        val current = listing
        if (current != null && current.encrypted) {
            if (!current.passwordSupported) {
                scope.launch { snackbar.showSnackbar(tr("这个压缩包的内容已加密，当前格式暂不支持输入密码")) }
                return
            }
            promptPassword(tr("这个压缩包有加密内容，请输入密码"), password.orEmpty()) { next ->
                password = next
                startExtractNow(destParent, next)
            }
            return
        }
        startExtractNow(destParent, null)
    }

    /** 把包内文件提取到缓存后交给外部应用打开（预览页里的「用其他应用打开」也走这条路）。 */
    fun openChildWithExternal(child: ArchiveChild, pwd: String? = password) {
        val archiveFile = currentArchiveFile()
        if (archiveFile == null) {
            scope.launch { snackbar.showSnackbar(tr("无法打开压缩包")) }
            return
        }
        if (child.size > MAX_INNER_PREVIEW_BYTES) {
            val size = Formatter.formatShortFileSize(context, child.size)
            scope.launch { snackbar.showSnackbar(trF("「%1\$s」太大（%2\$s），请先解压后再打开", child.name, size)) }
            return
        }
        val current = listing
        if (child.encrypted && current != null && !current.passwordSupported) {
            scope.launch { snackbar.showSnackbar(tr("这个文件已加密，当前格式暂不支持输入密码")) }
            return
        }
        if (child.encrypted && pwd == null) {
            promptPassword(tr("这个文件已加密，请输入压缩包密码"), "") { next ->
                scope.launch { openChildWithExternal(child, next) }
            }
            return
        }
        scope.launch {
            innerBusy = child.name
            val (result, dir) = extractInnerFile(archiveFile, child, pwd, context)
            innerBusy = null
            val filePath = result.file
            if (!result.ok || filePath == null) {
                runCatching { dir.deleteRecursively() }
                if (result.errorCode == "wrong_password" || result.errorCode == "encrypted") {
                    password = null
                    val wrong = result.errorCode == "wrong_password"
                    promptPassword(if (wrong) tr("密码不正确，请重试") else tr("这个文件已加密，请输入压缩包密码"), "") { next ->
                        scope.launch { openChildWithExternal(child, next) }
                    }
                } else {
                    snackbar.showSnackbar(trF("无法打开「%1\$s」：%2\$s", child.name, result.error  ?: "未知错误"))
                }
                return@launch
            }
            if (pwd != null) password = pwd
            runCatching { tempDir?.deleteRecursively() }
            tempDir = dir
            val file = File(filePath)
            val uri = runCatching {
                androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
            if (uri == null) {
                snackbar.showSnackbar(tr("无法生成文件链接"))
                return@launch
            }
            val ext = child.name.substringAfterLast('.', "").lowercase()
            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, tr("用其他应用打开")))
            }.onFailure {
                snackbar.showSnackbar(tr("找不到能打开它的应用"))
            }
        }
    }

    fun openChild(child: ArchiveChild, pwd: String? = password) {
        if (child.isDir) {
            currentPath = child.path.trimEnd('/') + "/"
            return
        }
        val archiveFile = currentArchiveFile()
        if (archiveFile == null) {
            scope.launch { snackbar.showSnackbar(tr("无法打开压缩包")) }
            return
        }
        if (child.size > MAX_INNER_PREVIEW_BYTES) {
            val size = Formatter.formatShortFileSize(context, child.size)
            scope.launch { snackbar.showSnackbar(trF("「%1\$s」太大（%2\$s），请先解压后再打开", child.name, size)) }
            return
        }
        val current = listing
        if (child.encrypted && current != null && !current.passwordSupported) {
            scope.launch { snackbar.showSnackbar(tr("这个文件已加密，当前格式暂不支持输入密码")) }
            return
        }
        if (child.encrypted && pwd == null) {
            promptPassword(tr("这个文件已加密，请输入压缩包密码"), "") { next ->
                scope.launch { openChild(child, next) }
            }
            return
        }
        scope.launch {
            innerBusy = child.name
            val (result, dir) = extractInnerFile(archiveFile, child, pwd, context)
            innerBusy = null
            val filePath = result.file
            if (!result.ok || filePath == null) {
                runCatching { dir.deleteRecursively() }
                if (result.errorCode == "wrong_password" || result.errorCode == "encrypted") {
                    password = null
                    val wrong = result.errorCode == "wrong_password"
                    promptPassword(if (wrong) tr("密码不正确，请重试") else tr("这个文件已加密，请输入压缩包密码"), "") { next ->
                        scope.launch { openChild(child, next) }
                    }
                } else {
                    snackbar.showSnackbar(trF("无法打开「%1\$s」：%2\$s", child.name, result.error  ?: "未知错误"))
                }
            } else {
                if (pwd != null) password = pwd
                runCatching { tempDir?.deleteRecursively() }
                tempDir = dir
                previewEntry = Entry(LocalNode(File(filePath)))
            }
        }
    }

    fun runChange(opsJson: String, successMessage: String, pwd: String? = password) {
        val file = localFile
        if (file == null) {
            val message = if (remoteNode != null) {
                tr("远程压缩包暂不支持直接修改，请先下载到本机目录")
            } else {
                tr("SAF 压缩包请先复制到本机目录再修改")
            }
            scope.launch { snackbar.showSnackbar(message) }
            return
        }
        if (busyText != null) return
        busyText = tr("正在更新压缩包…")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ArkeNative.archiveChange(file.absolutePath, opsJson, pwd)
            }
            busyText = null
            if (result.ok) {
                password = pwd
                snackbar.showSnackbar(successMessage)
                loadListing(pwd)
            } else if (result.errorCode == "encrypted" || result.errorCode == "wrong_password") {
                promptPassword(
                    if (result.errorCode == "wrong_password") tr("密码不正确，请重试") else result.error,
                    "",
                ) { next -> runChange(opsJson, successMessage, next) }
            } else {
                snackbar.showSnackbar(result.error ?: tr("修改压缩包失败"))
            }
        }
    }

    fun addFilesFromUris(uris: List<Uri>) {
        val file = localFile
        if (file == null) {
            val message = if (remoteNode != null) {
                tr("远程压缩包暂不支持直接修改，请先下载到本机目录")
            } else {
                tr("SAF 压缩包请先复制到本机目录再修改")
            }
            scope.launch { snackbar.showSnackbar(message) }
            return
        }
        if (busyText != null) return
        busyText = tr("正在添加文件…")
        val prefix = currentPath
        scope.launch {
            val addDir = File(context.cacheDir, "archive-add/${UUID.randomUUID()}").apply { mkdirs() }
            var failure: String? = null
            val ops = JSONArray()
            var prepared = 0
            withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                val seen = mutableSetOf<String>()
                for ((index, uri) in uris.withIndex()) {
                    val display = queryDisplayName(context, uri)
                        ?: uri.lastPathSegment?.substringAfterLast('/')
                        ?: trF("文件-%1\$s", index + 1)
                    val safe = FileNames.safeReceiveName(display, trF("文件-%1\$s", index + 1))
                    if (!seen.add(safe)) {
                        failure = trF("选中的文件里有同名项「%1\$s」，请分批添加或先改名", safe)
                        break
                    }
                    val temp = File(addDir, "item-$index.bin")
                    val copied = runCatching {
                        val input = resolver.openInputStream(uri) ?: error(tr("无法读取所选文件"))
                        input.use { src -> temp.outputStream().use { dst -> src.copyTo(dst) } }
                    }
                    if (copied.isFailure) {
                        failure = trF("读取「%1\$s」失败：%2\$s", safe, copied.exceptionOrNull()?.message  ?: "未知错误")
                        break
                    }
                    ops.put(
                        JSONObject()
                            .put("op", "add")
                            .put("from", temp.absolutePath)
                            .put("to", prefix + safe)
                            .put("clash", "fail"),
                    )
                    prepared++
                }
            }
            if (failure != null || prepared == 0) {
                addDir.deleteRecursively()
                busyText = null
                snackbar.showSnackbar(failure ?: tr("没有选择文件"))
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                ArkeNative.archiveChange(file.absolutePath, ops.toString(), password)
            }
            addDir.deleteRecursively()
            busyText = null
            if (result.ok) {
                snackbar.showSnackbar(trF("已添加 %1\$s 个文件", result.files))
                loadListing(password)
            } else if (result.errorCode == "encrypted" || result.errorCode == "wrong_password") {
                promptPassword(
                    if (result.errorCode == "wrong_password") tr("密码不正确，请重试") else result.error,
                    "",
                ) { next ->
                    password = next
                    addFilesFromUris(uris)
                }
            } else {
                snackbar.showSnackbar(result.error ?: tr("添加文件失败"))
            }
        }
    }

    val addFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> if (!uris.isNullOrEmpty()) addFilesFromUris(uris) }

    // 内嵌预览（压缩包内的文件取到缓存后交给预览页）
    previewEntry?.let { inner ->
        PreviewScreen(
            entry = inner,
            onClose = {
                previewEntry = null
                runCatching { tempDir?.deleteRecursively() }
                tempDir = null
            },
        )
        return
    }

    fun goUp(): Boolean {
        if (currentPath.isEmpty()) return false
        currentPath = currentPath.trimEnd('/').substringBeforeLast('/', "")
        if (currentPath.isNotEmpty()) currentPath += "/"
        return true
    }

    BackHandler { if (!goUp()) onClose() }

    val currentListing = listing
    val editable = localFile != null && currentListing?.changeable == true
    val children = remember(currentListing, currentPath) {
        if (currentListing != null && currentListing.ok) {
            archiveChildren(currentListing.items, currentPath)
        } else {
            emptyList()
        }
    }
    val subtitle = when {
        currentPath.isNotEmpty() -> trF("压缩包内：/%1\$s", currentPath.trimEnd('/'))
        currentListing != null && currentListing.ok -> buildString {
            append(currentListing.kindLabel)
            append(trF(" · %1\$s 个文件", currentListing.files))
            if (currentListing.dirs > 0) append(trF(" · %1\$s 个文件夹", currentListing.dirs))
            append(trF(" · 解压后约 %1\$s", Formatter.formatShortFileSize(context, currentListing.size)))
            if (currentListing.encrypted) append(tr(" · 已加密"))
            if (editable) append(tr(" · 可编辑"))
            if (!currentListing.complete) append(tr("（条目未读全）"))
        }

        else -> tr("压缩包")
    }

    val c = Arke.colors
    Scaffold(
        containerColor = c.ground,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (currentListing?.ok == true && localFile != null) {
                androidx.compose.material3.ExtendedFloatingActionButton(
                    onClick = { startExtract(null) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_arke_restore),
                            contentDescription = null,
                            tint = Arke.colors.onSignal,
                        )
                    },
                    text = { Text(tr("解压"), color = Arke.colors.onSignal) },
                    containerColor = Arke.colors.signal,
                )
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = c.ground,
                    titleContentColor = c.ink,
                    navigationIconContentColor = c.ink,
                    actionIconContentColor = c.ink,
                ),
                navigationIcon = {
                    IconButton(onClick = { if (!goUp()) onClose() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arke_arrow_left),
                            contentDescription = if (currentPath.isEmpty()) tr("返回") else tr("上一级"),
                            tint = c.ink,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    ArkeTextButton(
                        text = tr("解压"),
                        onClick = { startExtract(null) },
                        enabled = currentListing?.ok == true,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arke_more),
                                contentDescription = tr("更多"),
                                tint = c.ink,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(tr("解压到…")) },
                                enabled = currentListing?.ok == true && localFile != null,
                                onClick = {
                                    menuOpen = false
                                    folderPicker = true
                                },
                            )
                            if (editable) {
                                DropdownMenuItem(
                                    text = { Text(tr("新建文件夹")) },
                                    onClick = {
                                        menuOpen = false
                                        newFolderDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("添加文件…")) },
                                    onClick = {
                                        menuOpen = false
                                        addFilePicker.launch(arrayOf("*/*"))
                                    },
                                )
                            } else if (localFile != null && currentListing?.ok == true && currentListing.changeError != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = currentListing.changeError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    },
                                    enabled = false,
                                    onClick = {},
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(tr("刷新")) },
                                onClick = {
                                    menuOpen = false
                                    scope.launch { loadListing(password) }
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 4.dp, vertical = 3.dp),
        ) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = c.signal,
                )

                currentListing == null || !currentListing.ok -> Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_info),
                        contentDescription = null,
                        tint = c.danger,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = tr("无法浏览压缩包"),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.ink,
                    )
                    Text(
                        text = currentListing?.error ?: tr("未知错误"),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                    )
                    if (currentListing?.errorCode == "encrypted" || currentListing?.errorCode == "wrong_password") {
                        Spacer(Modifier.size(2.dp))
                        ArkePrimaryButton(
                            text = tr("输入密码"),
                            onClick = {
                                promptPassword(currentListing?.error, "") { next ->
                                    scope.launch { loadListing(next) }
                                }
                            },
                        )
                    }
                }

                children.isEmpty() -> Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_folder),
                        contentDescription = null,
                        tint = c.subtle,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = if (currentPath.isEmpty()) tr("这个压缩包是空的") else tr("这个文件夹在压缩包里是空的"),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.ink,
                    )
                    if (editable) {
                        ArkeTextButton(text = tr("添加文件"), onClick = { addFilePicker.launch(arrayOf("*/*")) })
                    }
                }

                else -> Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(12.dp),
                    color = c.paper,
                    border = BorderStroke(1.dp, c.line),
                ) {
                    val truncated = !currentListing.complete || currentListing.items.size >= ARCHIVE_MAX_ITEMS
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 截断提示固定在上方，不随 20000 条列表滚走。
                        if (truncated) {
                            Text(
                                text = trF("压缩包条目很多，只列出了前 %1\$s 项；解压后可查看完整内容。", ARCHIVE_MAX_ITEMS),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.signalWash)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        ) {
                            items(children, key = { it.path }) { child ->
                                ArchiveChildRow(
                                    child = child,
                                    editable = editable,
                                    menuExpanded = rowMenuPath == child.path,
                                    onClick = { openChild(child) },
                                    onMenuOpen = { rowMenuPath = child.path },
                                    onMenuDismiss = { if (rowMenuPath == child.path) rowMenuPath = null },
                                    onRename = {
                                        rowMenuPath = null
                                        renameChild = child
                                    },
                                    onDelete = {
                                        rowMenuPath = null
                                        deleteChild = child
                                    },
                                    onOpenExternal = { openChildWithExternal(child) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    innerBusy?.let { name ->
        ArkeDialog(
            onDismissRequest = {},
            title = tr("正在从压缩包取出文件"),
            buttons = {},
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = c.signal,
                trackColor = c.wash,
            )
            Text(
                text = "「$name」",
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    busyText?.let { text ->
        ArkeDialog(
            onDismissRequest = {},
            title = text,
            buttons = {},
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = c.signal,
                trackColor = c.wash,
            )
            Text(
                text = tr("修改过程中会重写整个 zip，请稍候…"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }

    passwordDialog?.let { request ->
        ArchivePasswordDialog(
            message = request.message,
            initial = request.initial,
            onDismiss = { passwordDialog = null },
            onConfirm = { text ->
                passwordDialog = null
                request.onConfirm(text)
            },
        )
    }

    if (newFolderDialog) {
        ArchiveTextDialog(
            title = tr("新建文件夹"),
            label = tr("文件夹名称"),
            initial = "",
            confirmLabel = tr("新建"),
            onDismiss = { newFolderDialog = false },
            onConfirm = { name ->
                if (name.contains('/') || name.contains('\\') || name == "." || name == "..") {
                    scope.launch { snackbar.showSnackbar(tr("名称不能包含 / 或 \\，也不能是 . 或 ..")) }
                } else {
                    newFolderDialog = false
                    val path = currentPath + name
                    val ops = JSONArray()
                        .put(JSONObject().put("op", "mkdir").put("path", path))
                        .toString()
                    runChange(ops, trF("已新建文件夹「%1\$s」", name))
                }
            },
        )
    }

    renameChild?.let { child ->
        ArchiveTextDialog(
            title = tr("重命名"),
            label = tr("新名称"),
            initial = child.name,
            confirmLabel = tr("重命名"),
            onDismiss = { renameChild = null },
            onConfirm = { newName ->
                if (newName.contains('/') || newName.contains('\\') || newName == "." || newName == "..") {
                    scope.launch { snackbar.showSnackbar(tr("名称不能包含 / 或 \\，也不能是 . 或 ..")) }
                } else {
                    renameChild = null
                    val parentPrefix = child.path.substringBeforeLast('/', "")
                        .let { if (it.isEmpty()) "" else "$it/" }
                    val to = parentPrefix + newName
                    if (to != child.path) {
                        val ops = JSONArray()
                            .put(
                                JSONObject()
                                    .put("op", "move")
                                    .put("from", child.path)
                                    .put("to", to)
                                    .put("clash", "fail"),
                            )
                            .toString()
                        runChange(ops, trF("已重命名为「%1\$s」", newName))
                    }
                }
            },
        )
    }

    deleteChild?.let { child ->
        ArchiveConfirmDialog(
            title = trF("删除「%1\$s」", child.name),
            message = if (child.isDir) {
                tr("会删除这个文件夹及其中的全部内容，删除后无法恢复。")
            } else {
                tr("会从压缩包里删除这个文件，删除后无法恢复。")
            },
            confirmLabel = tr("删除"),
            danger = true,
            onDismiss = { deleteChild = null },
            onConfirm = {
                deleteChild = null
                val ops = JSONArray()
                    .put(JSONObject().put("op", "delete").put("path", child.path))
                    .toString()
                runChange(ops, trF("已删除「%1\$s」", child.name))
            },
        )
    }

    if (folderPicker) {
        ArchiveFolderPickerDialog(
            initialDir = localFile?.parentFile ?: File("/storage/emulated/0"),
            archiveDir = localFile?.parentFile,
            onDismiss = { folderPicker = false },
            onPick = { dir -> startExtract(LocalNode(dir)) },
        )
    }
}
