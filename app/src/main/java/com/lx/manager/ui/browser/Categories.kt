package com.lx.manager.ui.browser

import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.lx.manager.R
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.files.FileKind
import com.lx.manager.core.files.fileKindOf
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.Place
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.nativebridge.ArkeNative
import com.lx.manager.ui.icons.ArkeEntryIcon
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeTextButton
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 分类直达：用全盘索引的查询语法直接列出某一类文件。
 * 上游索引对「只带过滤器、不带名称」的查询默认按修改时间从新到旧排列，
 * 所以「最近文件」就是 `file:` 一个条件，不用额外接口。
 */
enum class CategoryKind(
    val id: String,
    val title: String,
    val query: String,
    val iconRes: Int,
    val iconTint: Color,
) {
    IMAGES("images", tr("图片"), "ext:jpg;jpeg;png;webp;gif;bmp;heic;heif", R.drawable.ic_arke_cat_image, Color(0xFFE0668F)),
    VIDEOS("videos", tr("视频"), "ext:mp4;mkv;avi;mov;webm;3gp;3g2;m4v;ts", R.drawable.ic_arke_cat_video, Color(0xFF8A6CF0)),
    AUDIO("audio", tr("音频"), "ext:mp3;flac;wav;ogg;oga;m4a;aac;opus;amr;wma", R.drawable.ic_arke_cat_audio, Color(0xFFE8A33D)),
    DOCS("docs", tr("文档"), "ext:pdf;doc;docx;xls;xlsx;ppt;pptx;odt;ods;odp;epub;md;csv;rtf", R.drawable.ic_arke_cat_doc, Color(0xFF4E8DE8)),
    APKS("apks", tr("安装包"), "ext:apk", R.drawable.ic_arke_cat_apk, Color(0xFF3CB179)),
    ARCHIVES("archives", tr("压缩包"), "ext:zip;7z;rar;tar;gz;tgz;xz;bz2;tbz2;zst;tzst", R.drawable.ic_arke_zip, Color(0xFF7B8CA6)),
    RECENT("recent", tr("最近文件"), "file:", R.drawable.ic_arke_history, Color(0xFF64748B)),
    ;

    companion object {
        fun byId(id: String): CategoryKind? = entries.firstOrNull { it.id == id }
    }
}

/** 查询索引并转成与全盘搜索一致的结果行；索引服务没启动时返回空表。 */
internal suspend fun BrowserViewModel.categoryHits(kind: CategoryKind): List<SearchResultItem> =
    withContext(Dispatchers.IO) {
        val result = ArkeNative.indexQuery(kind.query, 400, false) ?: return@withContext emptyList()
        result.hits.map { hit ->
            val file = File(hit.path)
            val entry = Entry(
                node = LocalNode(file),
                name = hit.name.ifEmpty { file.name },
                isDirectory = hit.isDir,
                sizeBytes = if (hit.isDir) null else hit.size,
                modifiedAt = hit.modifiedAt.takeIf { it > 0 },
            )
            SearchResultItem(
                entry = entry,
                relativePath = repo.displayLocation(file.parent ?: hit.path),
            )
        }
    }

/** 存储卷 + 容量信息（容量读取失败时为 null，界面隐藏容量条）。 */
internal data class VolumeSpace(val entry: Entry, val usedBytes: Long?, val totalBytes: Long?)

/** 抽屉「存储与位置」区的数据分组：物理卷（带容量）/ 应用专属目录 / 已保存网络位置。 */
internal data class DrawerLocations(
    val volumes: List<VolumeSpace> = emptyList(),
    val appHome: List<Entry> = emptyList(),
    val remotes: List<Entry> = emptyList(),
)

/**
 * 抽屉位置数据：剔除「添加网络位置」等动作伪项；应用专属目录与内部存储同一分区，
 * 放进 appHome 组只显示名称不显示容量条，避免把系统盘占用误当成专属目录占用。
 */
internal suspend fun BrowserViewModel.drawerLocations(): DrawerLocations = withContext(Dispatchers.IO) {
    val all = runCatching {
        repo.list(Place.Volumes, showHidden = false, order = com.lx.manager.core.files.SortOrder())
    }.getOrDefault(emptyList())
        .filter { it.action == null }
    val volumes = mutableListOf<VolumeSpace>()
    val appHome = mutableListOf<Entry>()
    val remotes = mutableListOf<Entry>()
    for (entry in all) {
        when {
            entry.node is RemoteNode -> remotes += entry
            entry.node is LocalNode && repo.needsAllFilesAccess(entry.node) -> {
                val file = (entry.node as LocalNode).file
                val stat = runCatching { StatFs(file.absolutePath) }.getOrNull()
                volumes += if (stat != null && stat.totalBytes > 0) {
                    VolumeSpace(entry, usedBytes = stat.totalBytes - stat.availableBytes, totalBytes = stat.totalBytes)
                } else {
                    VolumeSpace(entry, null, null)
                }
            }

            else -> appHome += entry
        }
    }
    DrawerLocations(volumes = volumes, appHome = appHome, remotes = remotes)
}

/** 跳到公共下载目录；未授权时提示原因。 */
internal fun BrowserViewModel.openDownloads(paneId: Int) {
    if (!_state.value.permissionGranted) {
        _state.update { it.copy(message = tr("需要「所有文件访问」权限才能打开下载目录"), canUndo = false) }
        return
    }
    viewModelScope.launch {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val error = jumpToPath(paneId, downloads.absolutePath)
        if (error != null) {
            _state.update { it.copy(message = error, canUndo = false) }
        }
    }
}

/** 抽屉里「分类」分组的固定顺序（对齐 MT：文档 → 图片 → 视频 → 音频 → 压缩包 → 安装包 → 最近文件）。 */
internal val DRAWER_CATEGORIES = listOf(
    CategoryKind.DOCS,
    CategoryKind.IMAGES,
    CategoryKind.VIDEOS,
    CategoryKind.AUDIO,
    CategoryKind.ARCHIVES,
    CategoryKind.APKS,
    CategoryKind.RECENT,
)

/**
 * 左侧抽屉（对齐 MT 的浏览侧栏）：上区（存储卡 + 其他位置 + 网络连接 + 分类）可滚动，
 * 底部工具栏固定吸底（网络位置 / 回收站 / 任务 / 设置），横屏小高度下也不会被挤出屏幕。
 * 通过顶栏左上开关或左缘手势打开；选择后自动收起。
 */
@Composable
internal fun BrowserDrawerContent(
    locations: DrawerLocations,
    onOpenEntry: (Entry) -> Unit,
    onOpenCategory: (CategoryKind) -> Unit,
    onOpenDownloads: () -> Unit,
    onRequestRemote: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = Arke.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            if (locations.volumes.isNotEmpty()) {
                Text(
                    text = tr("存储"),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                Surface(
                    color = c.wash,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        locations.volumes.forEachIndexed { index, volume ->
                            if (index > 0) Spacer(Modifier.height(8.dp))
                            VolumeCardRow(volume = volume, onClick = { onOpenEntry(volume.entry) })
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            // 应用专属目录：与内部存储同分区，只给普通行不显示容量条
            locations.appHome.forEach { entry ->
                DrawerRow(
                    icon = {
                        ArkeEntryIcon(entry = entry, modifier = Modifier.size(22.dp))
                    },
                    label = entry.name,
                    onClick = { onOpenEntry(entry) },
                )
            }

            if (locations.remotes.isNotEmpty()) {
                Text(
                    text = tr("网络位置"),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                locations.remotes.forEach { entry ->
                    DrawerRow(
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_arke_cat_link),
                                contentDescription = null,
                                tint = Color(0xFF3B9AD9),
                                modifier = Modifier.size(21.dp),
                            )
                        },
                        label = entry.name,
                        onClick = { onOpenEntry(entry) },
                    )
                }
            }

            Text(
                text = tr("分类"),
                style = MaterialTheme.typography.labelLarge,
                color = c.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            DRAWER_CATEGORIES.forEach { kind ->
                DrawerRow(
                    icon = {
                        Icon(
                            painter = painterResource(kind.iconRes),
                            contentDescription = null,
                            tint = kind.iconTint,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    label = tr(kind.title),
                    onClick = { onOpenCategory(kind) },
                )
            }
            DrawerRow(
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_arrow_down),
                        contentDescription = null,
                        tint = c.signal,
                        modifier = Modifier.size(21.dp),
                    )
                },
                label = tr("下载"),
                onClick = onOpenDownloads,
            )
        }

        // 底部固定工具栏：不随上区滚动消失
        HorizontalDivider(color = c.line, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomDrawerAction(R.drawable.ic_arke_cat_link, tr("网络位置"), onClick = onRequestRemote, modifier = Modifier.weight(1f))
            BottomDrawerAction(R.drawable.ic_arke_trash, tr("回收站"), onClick = onOpenTrash, modifier = Modifier.weight(1f))
            BottomDrawerAction(R.drawable.ic_arke_clock, tr("任务"), onClick = onOpenTasks, modifier = Modifier.weight(1f))
            BottomDrawerAction(R.drawable.ic_arke_settings, tr("设置"), onClick = onOpenSettings, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun BottomDrawerAction(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Arke.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = c.ink,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 存储卡里的一卷：名称行 + 容量条 + 已用 / 剩余；容量读取失败时只显示名称。 */
@Composable
private fun VolumeCardRow(volume: VolumeSpace, onClick: () -> Unit) {
    val c = Arke.colors
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArkeEntryIcon(entry = volume.entry, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = volume.entry.name,
                style = MaterialTheme.typography.bodyMedium,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            volume.totalBytes?.let { total ->
                val used = volume.usedBytes ?: 0L
                Text(
                    text = "${(used * 100 / total).toInt().coerceIn(0, 100)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                )
            }
        }
        val total = volume.totalBytes
        if (total != null && total > 0) {
            val used = volume.usedBytes ?: 0L
            val fraction = (used.toFloat() / total).coerceIn(0f, 1f)
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(c.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (fraction >= 0.9f) c.danger else c.signal),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("已用 %1\$s · 剩余 %2\$s")
                    .replace("%1\$s", Formatter.formatShortFileSize(context, used))
                    .replace("%2\$s", Formatter.formatShortFileSize(context, total - used)),
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
            )
        }
    }
}

@Composable
private fun DrawerRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    val c = Arke.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 分类结果页：全屏覆盖在浏览器之上，关闭后列表滚动位置不变。
 * 图片 / 视频走照片瀑布流，其余为列表；支持长按多选（复制 / 移动 / 删除 / 分享 / 解压 / 压缩）
 * 与按来源目录的二级过滤；「最近文件」按 今天 / 昨天 / 本周 / 更早 分组。
 */
@Composable
internal fun CategoryPage(
    kind: CategoryKind,
    viewModel: BrowserViewModel,
    paneId: Int,
    onClose: () -> Unit,
    onPreview: (Entry) -> Unit,
    onShare: (List<Entry>) -> Unit,
    onOpenWith: (Entry) -> Unit,
    onRename: (Entry) -> Unit,
    onProperties: (Entry) -> Unit,
    onExtract: (List<Entry>) -> Unit,
    onDelete: (List<Entry>) -> Unit,
    onCompress: (List<Entry>) -> Unit,
) {
    val c = Arke.colors
    var loading by remember(kind) { mutableStateOf(true) }
    var indexCount by remember(kind) { mutableStateOf(-1) }
    var hits by remember(kind) { mutableStateOf<List<SearchResultItem>>(emptyList()) }
    var selectedKeys by remember(kind) { mutableStateOf(setOf<String>()) }
    var filterDir by remember(kind) { mutableStateOf<String?>(null) }
    var anchorKey by remember(kind) { mutableStateOf<String?>(null) }
    var refreshTick by remember(kind) { mutableStateOf(0) }

    LaunchedEffect(kind, refreshTick) {
        loading = true
        indexCount = ArkeNative.indexStatus()?.count ?: -1
        hits = viewModel.categoryHits(kind)
        loading = false
        selectedKeys = emptySet()
        anchorKey = null
    }

    LaunchedEffect(filterDir) {
        selectedKeys = emptySet()
        anchorKey = null
    }

    val dirOptions = remember(hits) {
        hits
            .mapNotNull { item -> dirKeyOf(item) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }
    }
    val visible = remember(hits, filterDir) {
        if (filterDir == null) hits else hits.filter { dirKeyOf(it) == filterDir }
    }
    val selectedItems = remember(visible, selectedKeys) {
        visible.filter { it.entry.node.key in selectedKeys }
    }
    val isGrid = kind == CategoryKind.IMAGES || kind == CategoryKind.VIDEOS
    val canExtractSel = selectedItems.isNotEmpty() &&
        selectedItems.all { fileKindOf(it.entry.name) == FileKind.ARCHIVE && it.entry.node is LocalNode }
    val canCompressSel = selectedItems.isNotEmpty() && selectedItems.all { it.entry.node is LocalNode }
    val singleSelected = selectedItems.size == 1

    fun openOrToggle(entry: Entry) {
        if (selectedKeys.isNotEmpty()) {
            selectedKeys = if (entry.node.key in selectedKeys) selectedKeys - entry.node.key else selectedKeys + entry.node.key
        } else if (entry.isDirectory) {
            val file = (entry.node as? LocalNode)?.file ?: return
            onClose()
            viewModel.jumpTo(paneId, Place.Folder(LocalNode(file)))
        } else {
            onPreview(entry)
        }
    }

    fun toggleSelect(entry: Entry) {
        if (entry.node.key in selectedKeys) {
            selectedKeys = selectedKeys - entry.node.key
        } else {
            selectedKeys = selectedKeys + entry.node.key
            anchorKey = entry.node.key
        }
    }

    fun rangeSelect(entry: Entry) {
        val anchorIndex = visible.indexOfFirst { it.entry.node.key == anchorKey }
        val index = visible.indexOfFirst { it.entry.node.key == entry.node.key }
        if (anchorKey == null || anchorIndex < 0 || index < 0) {
            toggleSelect(entry)
            return
        }
        selectedKeys = visible
            .subList(minOf(anchorIndex, index), maxOf(anchorIndex, index) + 1)
            .mapTo(HashSet()) { it.entry.node.key }
    }

    BackHandler(enabled = selectedKeys.isNotEmpty()) {
        selectedKeys = emptySet()
        anchorKey = null
    }
    BackHandler(enabled = selectedKeys.isEmpty() && filterDir != null) { filterDir = null }

    Surface(modifier = Modifier.fillMaxSize(), color = c.ground) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (selectedKeys.isNotEmpty()) {
                            selectedKeys = emptySet()
                            anchorKey = null
                        } else {
                            onClose()
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(
                            if (selectedKeys.isEmpty()) R.drawable.ic_arke_arrow_left else R.drawable.ic_arke_close,
                        ),
                        contentDescription = tr("返回"),
                        tint = c.ink,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(kind.title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.ink,
                    )
                    Text(
                        text = when {
                            loading -> tr("正在从索引读取…")
                            indexCount < 0 -> tr("全盘索引不可用")
                            selectedItems.isNotEmpty() -> tr("已选") + " ${selectedItems.size} " + tr("项")
                            hits.isEmpty() -> tr("没有找到") + tr(kind.title)
                            else -> visible.size.toString() + tr(" 项 · 已索引 ") + indexCount.toString() + tr(" 项")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!loading && selectedKeys.isEmpty()) {
                    ArkeTextButton(text = tr("刷新"), onClick = { refreshTick++ })
                }
                if (selectedKeys.isNotEmpty()) {
                    IconButton(
                        onClick = { visible.forEach { selectedKeys = selectedKeys + it.entry.node.key } },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SelectAll,
                            contentDescription = tr("全选"),
                            tint = c.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (!loading && hits.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryChip(label = tr("全部"), active = filterDir == null) { filterDir = null }
                    dirOptions.forEach { dir ->
                        CategoryChip(label = dir.substringAfterLast('/', dir), active = filterDir == dir) {
                            filterDir = dir
                        }
                    }
                }
            }

            when {
                loading -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = c.signal)
                    Spacer(Modifier.height(12.dp))
                    Text(tr("正在从索引读取…"), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }

                visible.isEmpty() -> CategoryEmptyState(kind, indexCount, onOpenSearch = {
                    onClose()
                    viewModel.openSearch(paneId)
                })

                isGrid -> PhotoGrid(
                    entries = visible.map { it.entry },
                    selectedKeys = selectedKeys,
                    active = true,
                    onClick = { entry -> openOrToggle(entry) },
                    onLongClick = { entry -> toggleSelect(entry) },
                    modifier = Modifier.weight(1f),
                    pinnedKeys = emptySet(),
                    onRangeSelect = { entry -> rangeSelect(entry) },
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    if (kind == CategoryKind.RECENT) {
                        recentSections(visible).forEach { section ->
                            item(key = "header:${section.title}") {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${section.items.size} " + tr("项"),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = c.muted,
                                    )
                                }
                            }
                            itemsIndexed(
                                section.items,
                                key = { index, item -> "${section.title}:${item.entry.node.key}#$index" },
                            ) { _, item ->
                                SearchHitRow(
                                    item = item,
                                    query = "",
                                    onClick = { openOrToggle(item.entry) },
                                    onLongClick = { toggleSelect(item.entry) },
                                )
                            }
                        }
                    } else {
                        itemsIndexed(visible, key = { index, item -> "${item.entry.node.key}#$index" }) { _, item ->
                            SearchHitRow(
                                item = item,
                                query = "",
                                onClick = { openOrToggle(item.entry) },
                                onLongClick = { toggleSelect(item.entry) },
                            )
                        }
                    }
                }
            }

            if (selectedItems.isNotEmpty()) {
                CategorySelectionBar(
                    count = selectedItems.size,
                    single = singleSelected,
                    canExtract = canExtractSel,
                    canCompress = canCompressSel,
                    onCopy = { viewModel.markClipboardEntries(selectedItems.map { it.entry }, move = false) },
                    onMove = { viewModel.markClipboardEntries(selectedItems.map { it.entry }, move = true) },
                    onRename = { selectedItems.firstOrNull()?.let { onRename(it.entry) } },
                    onProperties = { selectedItems.firstOrNull()?.let { onProperties(it.entry) } },
                    onOpenWith = { selectedItems.firstOrNull()?.let { onOpenWith(it.entry) } },
                    onDelete = { onDelete(selectedItems.map { it.entry }) },
                    onShare = { onShare(selectedItems.map { it.entry }) },
                    onExtract = { onExtract(selectedItems.map { it.entry }) },
                    onCompress = { onCompress(selectedItems.map { it.entry }) },
                    onClear = {
                        selectedKeys = emptySet()
                        anchorKey = null
                    },
                )
            }
        }
    }
}

/** 结果的来源目录键（用于二级过滤 chips）；拿不到位置时归入「其他」。 */
private fun dirKeyOf(item: SearchResultItem): String? {
    val path = item.relativePath
    if (path.isEmpty() || path == item.entry.name) return null
    return path.substringBeforeLast('/').ifEmpty { path }
}

/** 单个过滤 chip 的胶囊样式（对齐应用现有圆角语言）。 */
@Composable
private fun CategoryChip(label: String, active: Boolean, onClick: () -> Unit) {
    val c = Arke.colors
    Box(
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) c.signalWash else c.wash)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) c.signal else c.ink,
        )
    }
}

@Composable
private fun CategorySelectionBar(
    count: Int,
    single: Boolean,
    canExtract: Boolean,
    canCompress: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onProperties: () -> Unit,
    onOpenWith: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onExtract: () -> Unit,
    onCompress: () -> Unit,
    onClear: () -> Unit,
) {
    val c = Arke.colors
    Surface(color = c.ground) {
        Column {
            androidx.compose.material3.HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("已选") + " $count " + tr("项"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = c.ink,
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                )
                SelectionAction(tr("复制"), R.drawable.ic_arke_copy, onClick = onCopy, modifier = Modifier.width(68.dp))
                SelectionAction(tr("移动"), R.drawable.ic_arke_cut, onClick = onMove, modifier = Modifier.width(68.dp))
                SelectionAction(tr("重命名"), R.drawable.ic_arke_rename, enabled = single, onClick = onRename, modifier = Modifier.width(68.dp))
                SelectionAction(tr("属性"), R.drawable.ic_arke_info, enabled = single, onClick = onProperties, modifier = Modifier.width(68.dp))
                SelectionAction(tr("删除"), R.drawable.ic_arke_trash, danger = true, onClick = onDelete, modifier = Modifier.width(68.dp))
                SelectionAction(tr("分享"), R.drawable.ic_arke_open_with, onClick = onShare, modifier = Modifier.width(68.dp))
                SelectionAction(tr("用其他应用打开"), R.drawable.ic_arke_open_with, enabled = single, onClick = onOpenWith, modifier = Modifier.width(110.dp))
                SelectionAction(tr("解压"), R.drawable.ic_arke_restore, enabled = canExtract, onClick = onExtract, modifier = Modifier.width(68.dp))
                SelectionAction(tr("压缩"), R.drawable.ic_arke_zip, enabled = canCompress, onClick = onCompress, modifier = Modifier.width(68.dp))
                SelectionAction(tr("取消"), R.drawable.ic_arke_close, onClick = onClear, modifier = Modifier.width(68.dp))
            }
        }
    }
}

private data class RecentSection(val title: String, val items: List<SearchResultItem>)

/** 「最近文件」按 今天 / 昨天 / 本周 / 更早 分组（索引本身按修改时间倒序，这里只做桶划分）。 */
private fun recentSections(items: List<SearchResultItem>): List<RecentSection> {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    val todayStart = cal.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L
    val weekStart = todayStart - 7L * 86_400_000L
    fun bucket(item: SearchResultItem): String {
        val time = item.entry.modifiedAt ?: return tr("更早")
        return when {
            time >= todayStart -> tr("今天")
            time >= yesterdayStart -> tr("昨天")
            time >= weekStart -> tr("本周")
            else -> tr("更早")
        }
    }
    return listOf(tr("今天"), tr("昨天"), tr("本周"), tr("更早"))
        .map { title -> RecentSection(title, items.filter { bucket(it) == title }) }
        .filter { it.items.isNotEmpty() }
}

@Composable
private fun CategoryEmptyState(kind: CategoryKind, indexCount: Int, onOpenSearch: () -> Unit) {
    val c = Arke.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(kind.iconRes),
            contentDescription = null,
            tint = c.subtle,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (indexCount < 0) tr("全盘索引暂不可用") else tr("没有找到") + tr(kind.title),
            style = MaterialTheme.typography.titleSmall,
            color = c.ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                indexCount < 0 -> tr("索引服务没有启动；可以先到全盘搜索里点「重建索引」。")
                indexCount == 0 -> tr("索引还没有建立完成，稍等片刻或点「重建索引」后再试。")
                else -> tr("索引里没有这一类的文件；文件刚下载 / 移动过来时稍等索引刷新。")
            },
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        ArkeTextButton(text = tr("打开全盘搜索"), onClick = onOpenSearch)
    }
}
