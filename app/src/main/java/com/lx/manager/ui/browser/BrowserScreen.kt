package com.lx.manager.ui.browser

import com.lx.manager.core.i18n.tr

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.lx.manager.R
import com.lx.manager.core.prefs.ToolbarAction
import com.lx.manager.core.prefs.WallpaperScrim
import com.lx.manager.core.files.FileKind
import com.lx.manager.core.files.fileKindOf
import com.lx.manager.core.storage.AllFilesAccess
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.Place
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.core.storage.SafNode
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.core.task.TaskManager
import com.lx.manager.core.task.TaskStatus
import com.lx.manager.ui.tasks.TaskStrip
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeDialog
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeTextButton
import com.lx.manager.ui.theme.rememberWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lx.manager.core.i18n.trF

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    wallpaperPath: String?,
    wallpaperScrim: WallpaperScrim,
    onPreview: (Entry) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onRequestRemote: () -> Unit,
) {
    val context = LocalContext.current
    val c = Arke.colors
    val ui by viewModel.state.collectAsState()
    val activePaneId = ui.activePaneId
    val activeState by viewModel.paneFlow(activePaneId).collectAsState()
    // 顶栏面包屑：卷根 → … → 当前目录；切栏或换目录时重算
    val crumbs by produceState(emptyList(), activePaneId, activeState.placePath) {
        value = viewModel.breadcrumbPlaces(activePaneId)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val taskManager = remember { TaskManager.get(context) }
    val tasks by taskManager.tasks.collectAsState()
    val interruptedNotice by taskManager.interruptedNotice.collectAsState()
    val notifyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    val activeTask = tasks.firstOrNull {
        it.status == TaskStatus.RUNNING || it.status == TaskStatus.WAITING_CONFLICT
    } ?: tasks.firstOrNull { it.status == TaskStatus.QUEUED }
    val queuedTaskCount = tasks.count { it.status == TaskStatus.QUEUED }
    val wallpaper = rememberWallpaper(wallpaperPath)
    var showPlaces by remember { mutableStateOf(false) }
    var showShelf by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf<CategoryKind?>(null) }
    // 搜索打开（例如点桌面/长按图标的搜索快捷方式）时收起分类页与面板，让搜索在最上层
    LaunchedEffect(activeState.searchOpen) {
        if (activeState.searchOpen) {
            category = null
            showPlaces = false
            showShelf = false
        }
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var drawerLocations by remember { mutableStateOf(DrawerLocations()) }
    LaunchedEffect(drawerState.currentValue, drawerState.targetValue) {
        if (drawerState.currentValue == DrawerValue.Open || drawerState.targetValue == DrawerValue.Open) {
            drawerLocations = viewModel.drawerLocations()
        }
    }
    var jumpPaneId by remember { mutableStateOf<Int?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    // 压缩 / 解压 / 删除的目标条目：浏览器多选与分类页多选共用同一套对话框
    var compressTargets by remember { mutableStateOf<List<Entry>?>(null) }
    var compressDest by remember { mutableStateOf<Place.Folder?>(null) }
    var extractTargets by remember { mutableStateOf<List<Entry>?>(null) }
    var renameTarget by remember { mutableStateOf<Entry?>(null) }
    var batchTargets by remember { mutableStateOf<BatchTargets?>(null) }
    var propertiesTarget by remember { mutableStateOf<Entry?>(null) }
    var confirmDeleteTargets by remember { mutableStateOf<List<Entry>?>(null) }

    val selectedEntries = remember(activeState.visibleEntries, activeState.selectedKeys) {
        activeState.visibleEntries.filter { !it.requiresAllFilesAccess && it.node.key in activeState.selectedKeys }
    }
    val pinnedKeys = remember(ui.pinned) { ui.pinned.mapTo(HashSet()) { it.key } }
    val otherPaneIsLocal = ui.dualMode && viewModel.otherPaneOf(activePaneId)
        ?.let { viewModel.currentFolder(it)?.node is LocalNode } == true
    val selectedAllPinned = selectedEntries.isNotEmpty() && selectedEntries.all { it.node.key in pinnedKeys }
    val currentFolderPinned = ui.pinned.any { it.key == viewModel.currentFolder(activePaneId)?.node?.key }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshPermission() }

    /** Android 11+ 跳到系统「所有文件访问权限」设置页；Android 8–10 弹运行时权限。 */
    fun requestAllFilesAccess() {
        val legacy = AllFilesAccess.legacyRuntimePermissions()
        if (legacy.isNotEmpty()) {
            legacyPermissionLauncher.launch(legacy)
            return
        }
        runCatching { context.startActivity(AllFilesAccess.settingsIntent(context)) }
            .onFailure {
                runCatching { context.startActivity(AllFilesAccess.allFilesListIntent()) }
            }
    }

    fun shareUriOf(node: StorageNode): Uri? = when (node) {
        is LocalNode -> runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", node.file)
        }.getOrNull()

        is SafNode -> node.doc.uri

        // 远程文件先取到本地缓存再生成 FileProvider 地址（调用方放到 IO 线程）
        is RemoteNode -> runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", node.cachedFile())
        }.getOrNull()
    }

    fun shareEntries(entries: List<Entry>) {
        val files = entries.filter { !it.isDirectory }
        if (files.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar(tr("文件夹暂不支持分享，请选择文件")) }
            return
        }
        scope.launch {
            val uris = withContext(Dispatchers.IO) { files.mapNotNull { shareUriOf(it.node) } }
            if (uris.isEmpty()) {
                snackbarHostState.showSnackbar(tr("无法生成分享链接"))
                return@launch
            }
            val intent = Intent().apply {
                action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
                type = "*/*"
                if (uris.size == 1) {
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                } else {
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(context.contentResolver, "files", uris[0]).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, trF("分享 %1\$s 项", files.size)))
            }.onFailure { err ->
                snackbarHostState.showSnackbar(trF("无法分享：%1\$s", err.message  ?: "没有可用应用"))
            }
        }
    }

    fun openWith(entry: Entry) {
        scope.launch {
            val uri = withContext(Dispatchers.IO) { shareUriOf(entry.node) }
            if (uri == null) {
                snackbarHostState.showSnackbar(tr("无法生成文件链接"))
                return@launch
            }
            val ext = entry.name.substringAfterLast('.', "").lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, tr("用其他应用打开")))
            }.onFailure { err ->
                snackbarHostState.showSnackbar(trF("找不到能打开它的应用：%1\$s", err.message.orEmpty()))
            }
        }
    }

    LaunchedEffect(interruptedNotice) {
        if (interruptedNotice > 0) {
            snackbarHostState.showSnackbar(
                trF("上次有 %1\$s 个任务在完成前被中断，可在「更多 → 任务」里查看", interruptedNotice),
            )
            taskManager.consumeInterruptedNotice()
        }
    }

    val hasActiveTasks = tasks.any { it.status.isActive }
    LaunchedEffect(hasActiveTasks) {
        if (hasActiveTasks && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(ui.message, ui.canUndo) {
        val message = ui.message
        if (message != null) {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (ui.canUndo) tr("撤销") else null,
                duration = if (ui.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && ui.canUndo) viewModel.undoLast()
            viewModel.consumeMessage()
        }
    }

    val activeHasSelection = activeState.selectedKeys.isNotEmpty()
    val activeHasArchive = activeState.archiveEntry != null
    BackHandler(enabled = !activeHasArchive && activeState.searchOpen) { viewModel.closeSearch(activePaneId) }
    BackHandler(enabled = !activeHasArchive && !activeState.searchOpen && activeHasSelection) { viewModel.clearSelection(activePaneId) }
    BackHandler(enabled = !activeHasArchive && !activeState.searchOpen && !activeHasSelection && activeState.canGoUp) {
        viewModel.goUp(activePaneId)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                BrowserDrawerContent(
                    locations = drawerLocations,
                    onOpenEntry = { entry ->
                        scope.launch { drawerState.close() }
                        when (val node = entry.node) {
                            is LocalNode -> viewModel.jumpTo(activePaneId, Place.Folder(node))
                            is RemoteNode -> viewModel.enter(activePaneId, entry)
                            else -> Unit
                        }
                    },
                    onOpenCategory = { kind ->
                        scope.launch { drawerState.close() }
                        category = kind
                    },
                    onOpenDownloads = {
                        scope.launch { drawerState.close() }
                        viewModel.openDownloads(activePaneId)
                    },
                    onRequestRemote = {
                        scope.launch { drawerState.close() }
                        onRequestRemote()
                    },
                    onOpenTrash = {
                        scope.launch { drawerState.close() }
                        onOpenTrash()
                    },
                    onOpenTasks = {
                        scope.launch { drawerState.close() }
                        onOpenTasks()
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                )
            }
        },
        gesturesEnabled = !activeState.searchOpen,
    ) {
        Scaffold(
            containerColor = c.ground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!ui.dualMode && activeState.searchOpen) {
                SearchTopBar(
                    query = activeState.query,
                    placeholder = if (activeState.searchGlobal) tr("全盘搜索（即输即搜）") else tr("搜索当前文件夹"),
                    onQueryChange = { viewModel.setQuery(activePaneId, it) },
                    onSubmit = { viewModel.submitSearch(activePaneId) },
                    onClose = { viewModel.closeSearch(activePaneId) },
                )
            } else {
                // 紧凑顶栏（参照 MT 的高度）：单栏时左侧为「返回上一级 / 退出多选」，
                // 中间名称 + 路径两行小字；双栏时每栏头部自带返回键与名称，顶栏只留右侧工具栏（高度再降 8dp）。
                // 右侧工具栏按钮可在设置里勾选（默认搜索 / 书签 / 存储位置 / 刷新），「更多」始终保留。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.ground)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (ui.dualMode) 40.dp else 48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!ui.dualMode) {
                            when {
                                activeHasSelection -> IconButton(
                                    onClick = { viewModel.clearSelection(activePaneId) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arke_close),
                                        contentDescription = tr("退出多选"),
                                        tint = c.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                activeState.isVolumesPlace -> IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arke_menu),
                                        contentDescription = tr("打开侧边栏"),
                                        tint = c.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                activeState.canGoUp -> IconButton(
                                    onClick = { viewModel.goUp(activePaneId) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arke_arrow_left),
                                        contentDescription = tr("返回上一级目录"),
                                        tint = c.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                else -> Spacer(Modifier.width(8.dp))
                            }
                        } else if (activeHasSelection) {
                            Spacer(Modifier.width(8.dp))
                        } else {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arke_menu),
                                    contentDescription = tr("打开侧边栏"),
                                    tint = c.ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (activeHasSelection) {
                            Text(
                                text = trF("已选 %1\$s 项", selectedEntries.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.ink,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 4.dp),
                            )
                            IconButton(
                                onClick = { viewModel.selectAll(activePaneId) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = tr("全选"),
                                    tint = c.ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            if (!ui.dualMode) {
                                if (activeState.isVolumesPlace) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    ) {
                                        Text(
                                            text = activeState.placeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = activeState.placePath,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.MiddleEllipsis,
                                        )
                                    }
                                } else {
                                    // 面包屑导航：逐段可点跳转（带完整层级栈），点空白处呼出「跳转路径」
                                    BreadcrumbBar(
                                        crumbs = crumbs,
                                        onJump = { place -> viewModel.jumpTo(activePaneId, place) },
                                        onOpenJumpDialog = { jumpPaneId = activePaneId },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            ToolbarActionButtons(
                                actions = Arke.toolbarActions,
                                ui = ui,
                                activeState = activeState,
                                activePaneId = activePaneId,
                                viewModel = viewModel,
                                onSearch = { viewModel.openSearch(activePaneId) },
                                onPlaces = { showPlaces = true },
                                onNewFolder = { showNewFolder = true },
                                onJump = { jumpPaneId = activePaneId },
                                onOpenTasks = onOpenTasks,
                                onOpenTrash = onOpenTrash,
                                onOpenSettings = onOpenSettings,
                                onOpenShelf = { showShelf = true },
                            )
                            BrowserOverflowMenu(
                                expanded = menuOpen,
                                onOpen = { menuOpen = true },
                                onDismiss = { menuOpen = false },
                                viewModel = viewModel,
                                ui = ui,
                                activeState = activeState,
                                activePaneId = activePaneId,
                                activeTaskCount = tasks.count { it.status.isActive },
                                onNewFolder = { showNewFolder = true },
                                onNewFile = { showNewFile = true },
                                onJump = { jumpPaneId = activePaneId },
                                onOpenTasks = onOpenTasks,
                                onOpenTrash = onOpenTrash,
                                onOpenSettings = onOpenSettings,
                                isCurrentFolderPinned = currentFolderPinned,
                                onTogglePinCurrent = { viewModel.togglePinCurrentFolder(activePaneId) },
                                onOpenShelf = { showShelf = true },
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            when {
                activeHasSelection -> SelectionBar(
                    singleSelected = selectedEntries.size == 1,
                    dualMode = ui.dualMode && viewModel.otherPaneOf(activePaneId) != null,
                    onCopy = viewModel::copySelected,
                    onMove = viewModel::moveSelected,
                    onCopyOther = viewModel::copySelectedToOtherPane,
                    onMoveOther = viewModel::moveSelectedToOtherPane,
                    onRename = {
                        if (selectedEntries.size == 1) {
                            renameTarget = selectedEntries.first()
                        } else if (selectedEntries.size > 1) {
                            val keys = activeState.selectedKeys
                            batchTargets = BatchTargets(
                                entries = selectedEntries,
                                reservedNames = activeState.entries
                                    .filter { it.node.key !in keys }
                                    .map { it.name }
                                    .toSet(),
                            )
                        }
                    },
                    onDelete = { confirmDeleteTargets = selectedEntries.toList() },
                    onShare = { shareEntries(selectedEntries) },
                    onCompress = {
                        compressDest = viewModel.currentFolder(activePaneId)
                        compressTargets = selectedEntries.toList()
                    },
                    canExtract = canExtractArchives(selectedEntries),
                    onExtract = { extractTargets = selectedEntries.toList() },
                    onProperties = { propertiesTarget = selectedEntries.firstOrNull() },
                    allPinned = selectedAllPinned,
                    onTogglePin = { viewModel.togglePinSelected(activePaneId) },
                    onAddShelf = { viewModel.addSelectedToShelf(activePaneId) },
                )

                !activeState.searchOpen && ui.clipboard != null -> ClipboardBar(
                    clipboard = ui.clipboard!!,
                    canPaste = !activeState.isVolumesPlace,
                    onPaste = viewModel::paste,
                    onClear = viewModel::clearClipboard,
                )
            }
        },
        floatingActionButton = {
            if (!ui.dualMode && !activeState.isVolumesPlace && !activeState.searchOpen &&
                !activeHasSelection && ui.clipboard == null
            ) {
                FloatingActionButton(
                    onClick = { showNewFolder = true },
                    modifier = Modifier.navigationBarsPadding(),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = c.signal,
                    contentColor = c.onSignal,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_folder_plus),
                        contentDescription = tr("新建文件夹"),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            activeTask?.let { task ->
                TaskStrip(
                    task = task,
                    queued = queuedTaskCount,
                    onClick = onOpenTasks,
                )
            }
            TabStrip(
                tabs = ui.tabs,
                activeTabId = ui.activeTabId,
                dualMode = ui.dualMode,
                onSelect = viewModel::selectTab,
                onClose = viewModel::closeTab,
                onAdd = viewModel::addTab,
                onToggleDual = { viewModel.setDualMode(!ui.dualMode) },
            )
            val activeTab = ui.tabs.firstOrNull { it.id == ui.activeTabId }
            val paneIds = activeTab?.paneIds?.let { ids ->
                if (ui.dualMode) ids.take(2) else ids.take(1)
            }.orEmpty()
            if (paneIds.size >= 2) {
                val first = paneIds[0]
                val second = paneIds[1]
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    if (maxWidth >= 600.dp) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            PaneHost(
                                viewModel = viewModel,
                                ui = ui,
                                paneId = first,
                                active = first == activePaneId,
                                dualPane = true,
                                wallpaper = wallpaper,
                                wallpaperScrim = wallpaperScrim,
                                pinnedKeys = pinnedKeys,
                                onOpenPin = { ref -> viewModel.openEntryRef(first, ref) },
                                onRemovePin = viewModel::removePin,
                                onPreview = onPreview,
                                onRequestJump = { jumpPaneId = it },
                                onRequestPermission = { requestAllFilesAccess() },
                                onOpenWith = { openWith(it) },
                                onRequestRemote = onRequestRemote,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.weight(1f),
                            )
                            VerticalDivider()
                            PaneHost(
                                viewModel = viewModel,
                                ui = ui,
                                paneId = second,
                                active = second == activePaneId,
                                dualPane = true,
                                wallpaper = wallpaper,
                                wallpaperScrim = wallpaperScrim,
                                pinnedKeys = pinnedKeys,
                                onOpenPin = { ref -> viewModel.openEntryRef(second, ref) },
                                onRemovePin = viewModel::removePin,
                                onPreview = onPreview,
                                onRequestJump = { jumpPaneId = it },
                                onRequestPermission = { requestAllFilesAccess() },
                                onOpenWith = { openWith(it) },
                                onRequestRemote = onRequestRemote,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            PaneHost(
                                viewModel = viewModel,
                                ui = ui,
                                paneId = first,
                                active = first == activePaneId,
                                dualPane = true,
                                wallpaper = wallpaper,
                                wallpaperScrim = wallpaperScrim,
                                pinnedKeys = pinnedKeys,
                                onOpenPin = { ref -> viewModel.openEntryRef(first, ref) },
                                onRemovePin = viewModel::removePin,
                                onPreview = onPreview,
                                onRequestJump = { jumpPaneId = it },
                                onRequestPermission = { requestAllFilesAccess() },
                                onOpenWith = { openWith(it) },
                                onRequestRemote = onRequestRemote,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.weight(1f),
                            )
                            HorizontalDivider()
                            PaneHost(
                                viewModel = viewModel,
                                ui = ui,
                                paneId = second,
                                active = second == activePaneId,
                                dualPane = true,
                                wallpaper = wallpaper,
                                wallpaperScrim = wallpaperScrim,
                                pinnedKeys = pinnedKeys,
                                onOpenPin = { ref -> viewModel.openEntryRef(second, ref) },
                                onRemovePin = viewModel::removePin,
                                onPreview = onPreview,
                                onRequestJump = { jumpPaneId = it },
                                onRequestPermission = { requestAllFilesAccess() },
                                onOpenWith = { openWith(it) },
                                onRequestRemote = onRequestRemote,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                paneIds.firstOrNull()?.let { paneId ->
                    PaneHost(
                        viewModel = viewModel,
                        ui = ui,
                        paneId = paneId,
                        active = true,
                        dualPane = false,
                        wallpaper = wallpaper,
                        wallpaperScrim = wallpaperScrim,
                        pinnedKeys = pinnedKeys,
                        onOpenPin = { ref -> viewModel.openEntryRef(paneId, ref) },
                        onRemovePin = viewModel::removePin,
                        onPreview = onPreview,
                        onRequestJump = { jumpPaneId = it },
                        onRequestPermission = { requestAllFilesAccess() },
                        onOpenWith = { openWith(it) },
                        onRequestRemote = onRequestRemote,
                        snackbarHostState = snackbarHostState,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    } // ModalNavigationDrawer

    compressTargets?.let { targets ->
        CompressDialog(
            defaultBaseName = compressBaseNameOf(targets, activeState.placeName),
            itemCount = targets.size,
            canAdvanced = targets.all { it.node is LocalNode } && compressDest?.node is LocalNode,
            onDismiss = { compressTargets = null },
            onConfirm = { request ->
                val dest = compressDest
                compressTargets = null
                if (dest != null) {
                    viewModel.compressEntries(targets, request, destFolder = dest, clearPaneId = activePaneId)
                }
            },
        )
    }

    extractTargets?.let { targets ->
        ExtractOptionsDialog(
            defaultFolderName = targets.firstOrNull()?.name?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() } ?: tr("已解压"),
            archiveCount = targets.size,
            hasOtherPane = otherPaneIsLocal,
            onDismiss = { extractTargets = null },
            onConfirm = { options ->
                val current = extractTargets
                extractTargets = null
                if (current != null) viewModel.extractSelected(activePaneId, current, options)
            },
        )
    }

    if (showNewFolder) {
        NameDialog(
            title = tr("新建文件夹"),
            initialName = tr("新建文件夹"),
            confirmLabel = tr("创建"),
            onDismiss = { showNewFolder = false },
            onConfirm = { name ->
                showNewFolder = false
                viewModel.createFolder(name)
            },
        )
    }

    if (showNewFile) {
        NameDialog(
            title = tr("新建文件"),
            initialName = tr("新建文件.txt"),
            confirmLabel = tr("创建"),
            onDismiss = { showNewFile = false },
            onConfirm = { name ->
                showNewFile = false
                viewModel.createFile(name)
            },
        )
    }

    renameTarget?.let { target ->
        NameDialog(
            title = tr("重命名"),
            initialName = target.name,
            confirmLabel = tr("确定"),
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                viewModel.rename(target, name)
            },
        )
    }

    confirmDeleteTargets?.let { targets ->
        val hasRemote = targets.any { it.node is RemoteNode }
        ArkeDialog(
            onDismissRequest = { confirmDeleteTargets = null },
            title = if (hasRemote) tr("永久删除？") else tr("移到回收站？"),
            subtitle = if (hasRemote) {
                trF("将永久删除选中的 %1\$s 项。网络位置上的项目不会进入回收站，删除后无法恢复。", targets.size)
            } else {
                trF("将把选中的 %1\$s 项移到回收站。删除后可在提示条点「撤销」立即还原，也可在右上角菜单的「回收站」里找回。", targets.size)
            },
            buttons = {
                ArkeTextButton(tr("取消"), onClick = { confirmDeleteTargets = null })
                ArkePrimaryButton(
                    text = if (hasRemote) tr("永久删除") else tr("移到回收站"),
                    danger = true,
                    onClick = {
                        val current = confirmDeleteTargets
                        confirmDeleteTargets = null
                        if (current != null) viewModel.deleteEntries(current, clearPaneId = activePaneId)
                    },
                )
            },
        )
    }

    ui.busy?.let { busy ->
        BusyDialog(busy = busy, onCancel = viewModel::cancelBusy)
    }

    batchTargets?.let { targets ->
        BatchRenameDialog(
            entries = targets.entries,
            reservedNames = targets.reservedNames,
            onDismiss = { batchTargets = null },
            onConfirm = { plan ->
                batchTargets = null
                viewModel.batchRename(plan)
            },
        )
    }

    propertiesTarget?.let { target ->
        PropertiesDialog(
            entry = target,
            viewModel = viewModel,
            onDismiss = { propertiesTarget = null },
        )
    }

    ui.remotePrompt?.let { prompt ->
        when (prompt) {
            is RemotePrompt.Password -> RemotePasswordDialog(
                prompt = prompt,
                onSubmit = { password, remember -> viewModel.submitRemotePassword(password, remember) },
                onDismiss = viewModel::dismissRemotePrompt,
            )

            is RemotePrompt.HostKey -> RemoteHostKeyDialog(
                prompt = prompt,
                onTrust = { key -> viewModel.trustRemoteHostKey(key) },
                onDismiss = viewModel::dismissRemotePrompt,
            )

            is RemotePrompt.Insecure -> RemoteInsecureDialog(
                prompt = prompt,
                onAllow = { viewModel.allowRemoteInsecure() },
                onDismiss = viewModel::dismissRemotePrompt,
            )
        }
    }

    if (showPlaces) {
        PlacesSheet(
            bookmarks = ui.bookmarks,
            recents = ui.recents,
            describe = viewModel::describeRef,
            canBookmarkCurrent = !activeState.isVolumesPlace,
            onAddCurrent = { viewModel.addBookmarkCurrent(activePaneId) },
            onOpen = { ref ->
                viewModel.openRef(activePaneId, ref)
                showPlaces = false
            },
            onPin = { ref -> viewModel.addBookmark(ref) },
            onRemoveBookmark = viewModel::removeBookmark,
            onClearRecents = viewModel::clearRecents,
            onDismiss = { showPlaces = false },
        )
    }

    if (showShelf) {
        ShelfSheet(
            items = ui.shelf,
            canPaste = !activeState.isVolumesPlace,
            onCopyHere = {
                showShelf = false
                viewModel.pasteShelf(move = false)
            },
            onMoveHere = {
                showShelf = false
                viewModel.pasteShelf(move = true)
            },
            onOpen = { ref ->
                showShelf = false
                viewModel.openEntryRef(activePaneId, ref)
            },
            onRemove = viewModel::removeFromShelf,
            onClear = viewModel::clearShelf,
            onDismiss = { showShelf = false },
        )
    }

    jumpPaneId?.let { paneId ->
        val paneState = viewModel.paneFlow(paneId).value
        PathJumpDialog(
            initialText = if (paneState.isVolumesPlace || paneState.placePath.startsWith("SAF")) "" else paneState.placePath,
            currentLocation = paneState.placePath,
            onDismiss = { jumpPaneId = null },
            onSubmit = { input -> viewModel.jumpToPath(paneId, input) },
        )
    }

    category?.let { kind ->
        CategoryPage(
            kind = kind,
            viewModel = viewModel,
            paneId = activePaneId,
            onClose = { category = null },
            onPreview = onPreview,
            onShare = { shareEntries(it) },
            onOpenWith = { openWith(it) },
            onRename = { renameTarget = it },
            onProperties = { propertiesTarget = it },
            onExtract = { extractTargets = it },
            onDelete = { confirmDeleteTargets = it },
            onCompress = { targets ->
                compressDest = (targets.firstOrNull()?.node as? LocalNode)?.file?.parentFile
                    ?.let { Place.Folder(LocalNode(it)) }
                compressTargets = targets
            },
        )
    }
}

/** 全部为本机压缩包时才可解压（浏览器多选栏与分类页选区栏共用）。 */
private fun canExtractArchives(entries: List<Entry>): Boolean =
    entries.isNotEmpty() && entries.all { fileKindOf(it.name) == FileKind.ARCHIVE && it.node is LocalNode }

/** 压缩对话框的默认名称：单选取文件主名，多选取第一项所在目录名（浏览器路径下即当前目录）。 */
private fun compressBaseNameOf(targets: List<Entry>, panePlaceName: String): String {
    if (targets.size == 1) {
        val name = targets.first().name
        return name.substringBeforeLast('.', name).ifBlank { name }
    }
    val parent = (targets.firstOrNull()?.node as? LocalNode)?.file?.parentFile?.name
    return parent?.takeIf { it.isNotBlank() } ?: panePlaceName.takeIf { it.isNotBlank() && it != "0" } ?: tr("压缩包")
}

/** 某些工具栏动作在「存储位置」页没有意义（没有当前目录）。 */
private fun toolbarActionAvailable(action: ToolbarAction, state: PaneUiState): Boolean = when (action) {
    ToolbarAction.HOME, ToolbarAction.NEW_FOLDER, ToolbarAction.SORT -> !state.isVolumesPlace
    else -> true
}

@Composable
private fun ToolbarIcon(icon: Int, description: String, tint: Color) {
    Icon(
        painter = painterResource(icon),
        contentDescription = description,
        tint = tint,
        modifier = Modifier.size(20.dp),
    )
}

/** 顶栏右侧可自定义的工具栏按钮；顺序固定按枚举，未勾选的动作仍可在「更多」菜单里找到。 */
@Composable
private fun ToolbarActionButtons(
    actions: List<ToolbarAction>,
    ui: BrowserUiState,
    activeState: PaneUiState,
    activePaneId: Int,
    viewModel: BrowserViewModel,
    onSearch: () -> Unit,
    onPlaces: () -> Unit,
    onNewFolder: () -> Unit,
    onJump: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShelf: () -> Unit,
) {
    val c = Arke.colors
    val selected = actions.toSet()
    ToolbarAction.entries.forEach { action ->
        if (action !in selected || !toolbarActionAvailable(action, activeState)) return@forEach
        when (action) {
            ToolbarAction.SEARCH -> IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_search, tr(action.label), c.ink)
            }

            ToolbarAction.PLACES -> IconButton(onClick = onPlaces, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_pin, tr(action.label), c.ink)
            }

            ToolbarAction.HOME -> IconButton(onClick = { viewModel.goHome(activePaneId) }, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_drive, tr(action.label), c.ink)
            }

            ToolbarAction.REFRESH -> IconButton(onClick = { viewModel.refreshActiveTab() }, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_refresh, tr(action.label), c.ink)
            }

            ToolbarAction.NEW_FOLDER -> IconButton(onClick = onNewFolder, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_folder_plus, tr(action.label), c.ink)
            }

            ToolbarAction.JUMP -> IconButton(onClick = onJump, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_copy_path, tr(action.label), c.ink)
            }

            ToolbarAction.DUAL -> IconButton(
                onClick = { viewModel.setDualMode(!ui.dualMode) },
                modifier = Modifier.size(40.dp),
            ) {
                ToolbarIcon(
                    R.drawable.ic_arke_split,
                    tr(action.label),
                    if (ui.dualMode) c.signal else c.ink,
                )
            }

            ToolbarAction.HIDDEN -> IconButton(
                onClick = { viewModel.toggleHidden() },
                modifier = Modifier.size(40.dp),
            ) {
                ToolbarIcon(
                    R.drawable.ic_arke_eye_off,
                    tr(action.label),
                    if (ui.showHidden) c.signal else c.ink,
                )
            }

            ToolbarAction.SORT -> SortToolbarMenuButton(viewModel = viewModel, activeState = activeState, activePaneId = activePaneId)

            ToolbarAction.SHELF -> IconButton(onClick = onOpenShelf, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_layers, tr(action.label), c.ink)
            }

            ToolbarAction.TASKS -> IconButton(onClick = onOpenTasks, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_clock, tr(action.label), c.ink)
            }

            ToolbarAction.TRASH -> IconButton(onClick = onOpenTrash, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_trash, tr(action.label), c.ink)
            }

            ToolbarAction.SETTINGS -> IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                ToolbarIcon(R.drawable.ic_arke_settings, tr(action.label), c.ink)
            }
        }
    }
}
