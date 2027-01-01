package com.lx.manager.ui.browser

import com.lx.manager.core.i18n.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.files.FileKind
import com.lx.manager.core.files.fileKindOf
import com.lx.manager.core.prefs.EntryRef
import com.lx.manager.core.prefs.ViewMode
import com.lx.manager.core.prefs.WallpaperScrim
import com.lx.manager.core.prefs.pinnedFirst
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.EntryAction
import com.lx.manager.core.storage.LocalNode
import java.io.File
import kotlinx.coroutines.flow.collect
import com.lx.manager.ui.icons.ArkeNameIcon
import com.lx.manager.ui.preview.ArchiveExtractPeer
import com.lx.manager.ui.preview.ArchiveScreen
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeCard
import com.lx.manager.ui.theme.ArkePrimaryButton
import kotlinx.coroutines.launch
import com.lx.manager.core.i18n.trF

/** 一个浏览栏的主体：列目录 / 搜索 / 双栏标题条都在这里，各栏状态互相独立。 */
@Composable
internal fun PaneHost(
    viewModel: BrowserViewModel,
    ui: BrowserUiState,
    paneId: Int,
    active: Boolean,
    dualPane: Boolean,
    wallpaper: ImageBitmap?,
    wallpaperScrim: WallpaperScrim,
    pinnedKeys: Set<String>,
    onOpenPin: (EntryRef) -> Unit,
    onRemovePin: (String) -> Unit,
    onPreview: (Entry) -> Unit,
    onRequestJump: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenWith: (Entry) -> Unit,
    onRequestRemote: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val ps by viewModel.paneFlow(paneId).collectAsState()
    // 该栏的面包屑链：换目录或切换栏时重算，供双栏标题条的小号面包屑使用
    val paneCrumbs by produceState(emptyList(), paneId, ps.placePath) {
        value = viewModel.breadcrumbPlaces(paneId)
    }
    val scope = rememberCoroutineScope()
    val c = Arke.colors

    fun showUnsupported(entry: Entry) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = trF("暂不支持预览 .%1\$s", entry.name.substringAfterLast('.', "未知")),
                actionLabel = tr("用其他应用打开"),
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) onOpenWith(entry)
        }
    }

    /** 打开文件：双栏时压缩包在本栏内打开（保留双栏，另一栏作为解压目标），其余情况走整页预览。 */
    fun openFile(entry: Entry) {
        if (dualPane && fileKindOf(entry.name) == FileKind.ARCHIVE) {
            viewModel.openArchiveInPane(paneId, entry)
        } else {
            onPreview(entry)
        }
    }

    // 双栏时另一栏若停在普通本地文件夹，包内「解压到另一栏」的目标就是它的当前目录
    val peerDir by produceState<File?>(null, dualPane, paneId, ui.activeTabId) {
        val otherId = viewModel.otherPaneOf(paneId)
        if (!dualPane || otherId == null) {
            value = null
            return@produceState
        }
        viewModel.paneFlow(otherId).collect { otherPs ->
            value = if (otherPs.archiveEntry == null) {
                (viewModel.currentFolder(otherId)?.node as? LocalNode)?.file
            } else {
                null
            }
        }
    }

    fun handleClick(entry: Entry) {
        if (!active) viewModel.selectPane(paneId)
        when {
            // 「存储位置」页里的「添加网络位置」入口：打开连接管理，不是真实目录
            entry.action == EntryAction.ADD_REMOTE -> onRequestRemote()

            ps.selectedKeys.isNotEmpty() -> viewModel.toggleSelection(paneId, entry)

            entry.isDirectory -> {
                if (entry.requiresAllFilesAccess && !ui.permissionGranted) {
                    scope.launch {
                        snackbarHostState.showSnackbar(tr("需要先授予「所有文件访问」权限"))
                    }
                    onRequestPermission()
                } else {
                    viewModel.enter(paneId, entry)
                }
            }

            fileKindOf(entry.name) != FileKind.UNKNOWN -> openFile(entry)

            else -> showUnsupported(entry)
        }
    }

    fun handleSearchHit(item: SearchResultItem) {
        if (!active) viewModel.selectPane(paneId)
        val entry = item.entry
        if (entry.isDirectory) {
            viewModel.openSearchFolder(paneId, entry)
            return
        }
        if (fileKindOf(entry.name) != FileKind.UNKNOWN) {
            viewModel.submitSearch(paneId)
            openFile(entry)
            return
        }
        showUnsupported(entry)
    }

    val paneArchive = ps.archiveEntry
    if (paneArchive != null) {
        // 双栏内嵌压缩包浏览：该栏整栏显示压缩包页，另一栏保持原文件夹，双栏布局不变
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 3.dp)
                .activateOnTouch(enabled = dualPane && !active) { viewModel.selectPane(paneId) },
            shape = RoundedCornerShape(12.dp),
            color = if (dualPane && active) c.activePaper else c.paper,
            border = BorderStroke(1.dp, c.line),
        ) {
            ArchiveScreen(
                entry = paneArchive,
                onClose = { viewModel.closePaneArchive(paneId) },
                onOpenPreview = onPreview,
                backEnabled = active,
                extractPeer = peerDir?.let { dir -> ArchiveExtractPeer(dir.name.ifBlank { dir.absolutePath }, dir) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 3.dp)
            // 双栏时点击空白处或在栏内滑动，都把活动栏切到这一栏（不消费事件，不影响列表滚动）。
            .activateOnTouch(enabled = dualPane && !active) { viewModel.selectPane(paneId) },
        shape = RoundedCornerShape(12.dp),
        color = if (dualPane && active) c.activePaper else c.paper,
        border = BorderStroke(1.dp, c.line),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (dualPane) {
                PaneHeader(
                    state = ps,
                    active = active,
                    onActivate = { viewModel.selectPane(paneId) },
                    onBack = {
                        viewModel.selectPane(paneId)
                        viewModel.goUp(paneId)
                    },
                    onClearSelection = {
                        viewModel.selectPane(paneId)
                        viewModel.clearSelection(paneId)
                    },
                    onJump = {
                        viewModel.selectPane(paneId)
                        onRequestJump(paneId)
                    },
                    crumbs = paneCrumbs,
                    onJumpTo = { place ->
                        viewModel.selectPane(paneId)
                        viewModel.jumpTo(paneId, place)
                    },
                )
            }
            if (ps.searchOpen && dualPane) {
                PaneSearchBar(
                    query = ps.query,
                    placeholder = if (ps.searchGlobal) tr("全盘搜索（即输即搜）") else tr("搜索当前文件夹"),
                    onQueryChange = { viewModel.setQuery(paneId, it) },
                    onSubmit = { viewModel.submitSearch(paneId) },
                    onClose = { viewModel.closeSearch(paneId) },
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // 背景图（自定义或内置默认）只铺在文件列表区域（不覆盖栏头 / 搜索条与上下工具栏），
                // 上面叠一层纸色遮罩保证文字可读。
                if (wallpaper != null) {
                    val paperBase = if (dualPane && active) c.activePaper else c.paper
                    Image(
                        bitmap = wallpaper,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(paperBase.copy(alpha = wallpaperScrim.alpha)),
                    )
                }
                when {
                    ps.loading -> CircularProgressIndicator(
                        color = c.signal,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    ps.error != null -> ErrorState(
                        message = ps.error.orEmpty(),
                        onRetry = { viewModel.refresh(paneId) },
                        modifier = Modifier.align(Alignment.Center),
                    )

                    ps.searchOpen -> SearchPane(
                        state = ps,
                        ui = ui,
                        viewModel = viewModel,
                        paneId = paneId,
                        onEntryClick = ::handleClick,
                        onSearchHitClick = ::handleSearchHit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    ps.entries.isEmpty() -> EmptyState(Modifier.align(Alignment.Center))

                    else -> Column(modifier = Modifier.fillMaxSize()) {
                        if (ps.isVolumesPlace && !ui.permissionGranted) {
                            PermissionCard(onGrant = onRequestPermission)
                        }
                        if (ps.isVolumesPlace) {
                            GlobalSearchCard(state = ui, onClick = { viewModel.openSearch(paneId) })
                            if (ui.pinned.isNotEmpty()) {
                                PinnedStrip(pins = ui.pinned, onOpen = onOpenPin, onRemove = onRemovePin)
                            }
                        }
                        val effectiveView = if (ps.isVolumesPlace) ViewMode.LIST else ps.viewMode
                        val displayEntries = remember(ps.entries, pinnedKeys) {
                            pinnedFirst(ps.entries, pinnedKeys)
                        }
                        val onEntryLongClick: (Entry) -> Unit = { entry ->
                            if (!entry.requiresAllFilesAccess && !ps.isVolumesPlace) {
                                if (!active) viewModel.selectPane(paneId)
                                viewModel.toggleSelection(paneId, entry)
                            }
                        }
                        when (effectiveView) {
                            ViewMode.LIST -> EntryList(
                                entries = displayEntries,
                                selectedKeys = ps.selectedKeys,
                                active = active,
                                modifier = Modifier.weight(1f),
                                onClick = ::handleClick,
                                onLongClick = onEntryLongClick,
                                pinnedKeys = pinnedKeys,
                                onRangeSelect = { viewModel.selectRange(paneId, it.node.key) },
                            )

                            ViewMode.GRID -> EntryGrid(
                                entries = displayEntries,
                                selectedKeys = ps.selectedKeys,
                                active = active,
                                modifier = Modifier.weight(1f),
                                onClick = ::handleClick,
                                onLongClick = onEntryLongClick,
                                pinnedKeys = pinnedKeys,
                                onRangeSelect = { viewModel.selectRange(paneId, it.node.key) },
                            )

                            ViewMode.PHOTO -> PhotoGrid(
                                entries = displayEntries,
                                selectedKeys = ps.selectedKeys,
                                active = active,
                                modifier = Modifier.weight(1f),
                                onClick = ::handleClick,
                                onLongClick = onEntryLongClick,
                                pinnedKeys = pinnedKeys,
                                onRangeSelect = { viewModel.selectRange(paneId, it.node.key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit, modifier: Modifier = Modifier) {
    val c = Arke.colors
    ArkeCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arke_drive),
                    contentDescription = null,
                    tint = c.signal,
                    modifier = Modifier.size(20.dp),
                )
                Text(tr("需要「所有文件访问」权限"), style = MaterialTheme.typography.titleSmall, color = c.ink)
            }
            Text(
                text = tr("授权后才能浏览、修改内部存储和 SD 卡里的文件；应用专属目录不需要这个权限。\n") +
                    tr("点「去授权」打开系统设置页，打开开关后返回本页自动生效。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
            ArkePrimaryButton(text = tr("去授权"), onClick = onGrant)
        }
    }
}

@Composable
private fun GlobalSearchCard(state: BrowserUiState, onClick: () -> Unit) {
    val c = Arke.colors
    val roots = state.indexRootsLabel.ifEmpty { tr("本机存储") }
    ArkeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arke_search),
                contentDescription = null,
                tint = c.signal,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("全盘搜索"), style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(
                    text = trF("在%1\$s里即输即搜 · %2\$s", roots, indexStatusLine(state)),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_arke_chevron_right),
                contentDescription = null,
                tint = c.subtle,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 「存储位置」首页的收藏置顶快捷条：点开跳转 / 预览，右侧小叉取消置顶。 */
@Composable
private fun PinnedStrip(
    pins: List<EntryRef>,
    onOpen: (EntryRef) -> Unit,
    onRemove: (String) -> Unit,
) {
    val c = Arke.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = tr("收藏置顶"),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = c.muted,
            modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pins.forEach { ref ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .border(1.dp, c.line, RoundedCornerShape(8.dp))
                        .clickable { onOpen(ref) }
                        .padding(start = 9.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArkeNameIcon(name = ref.name, isDirectory = ref.isDirectory, size = 19.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = ref.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 116.dp),
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onRemove(ref.key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arke_close),
                            contentDescription = trF("取消置顶 %1\$s", ref.name),
                            tint = c.muted,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 在 Initial pass 观察触摸：非活动栏被按下后滑动（拖动列表）或空白点击抬起时激活该栏。
 * 只观察不消费，不干扰子项的点击、长按与列表滚动。
 */
private fun Modifier.activateOnTouch(enabled: Boolean, onActivate: () -> Unit): Modifier {
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            var downPosition: Offset? = null
            var activated = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when (event.type) {
                    PointerEventType.Press -> {
                        downPosition = event.changes.firstOrNull()?.position
                        activated = false
                    }

                    PointerEventType.Move -> {
                        val change = event.changes.firstOrNull() ?: continue
                        val down = downPosition ?: continue
                        if (!activated && (change.position - down).getDistance() > viewConfiguration.touchSlop) {
                            activated = true
                            onActivate()
                        }
                    }

                    PointerEventType.Release -> {
                        if (!activated) onActivate()
                        downPosition = null
                        activated = false
                    }

                    else -> Unit
                }
            }
        }
    }
}
