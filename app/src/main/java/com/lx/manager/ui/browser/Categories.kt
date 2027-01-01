package com.lx.manager.ui.browser

import android.os.Environment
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.lx.manager.R
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.files.fileKindOf
import com.lx.manager.core.storage.LocalNode
import com.lx.manager.core.storage.Place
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
enum class CategoryKind(val id: String, val title: String, val query: String, val iconRes: Int) {
    IMAGES("images", "图片", "ext:jpg;jpeg;png;webp;gif;bmp;heic;heif", R.drawable.ic_arke_view_photos),
    VIDEOS("videos", "视频", "ext:mp4;mkv;avi;mov;webm;3gp;3g2;m4v;ts", R.drawable.ic_arke_f_video_l),
    AUDIO("audio", "音频", "ext:mp3;flac;wav;ogg;oga;m4a;aac;opus;amr;wma", R.drawable.ic_arke_f_audio_l),
    DOCS("docs", "文档", "ext:pdf;doc;docx;xls;xlsx;ppt;pptx;odt;ods;odp;epub;md;csv;rtf", R.drawable.ic_arke_f_doc_l),
    APKS("apks", "安装包", "ext:apk", R.drawable.ic_arke_f_app_l),
    ARCHIVES("archives", "压缩包", "ext:zip;7z;rar;tar;gz;tgz;xz;bz2;tbz2;zst;tzst", R.drawable.ic_arke_zip),
    RECENT("recent", "最近文件", "file:", R.drawable.ic_arke_history),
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
            val entry = com.lx.manager.core.storage.Entry(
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


/** 抽屉顶部的存储卷列表（与「存储位置」页一致：内部存储、可移除卷、应用专属目录）。 */
internal suspend fun BrowserViewModel.volumeEntries(): List<com.lx.manager.core.storage.Entry> =
    withContext(Dispatchers.IO) {
        runCatching {
            repo.list(Place.Volumes, showHidden = false, order = com.lx.manager.core.files.SortOrder())
        }.getOrDefault(emptyList())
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


/** 抽屉里「浏览」分组的固定顺序（对齐 MT：文档 → 图片 → 视频 → 音频 → 压缩包 → 安装包 → 最近文件）。 */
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
 * 左侧抽屉（对齐 MT 的浏览侧栏）：存储卷 + 分类直达 + 下载。
 * 通过顶栏左上开关或左缘手势打开；选择后自动收起。
 */
@Composable
internal fun BrowserDrawerContent(
    volumes: List<com.lx.manager.core.storage.Entry>,
    onOpenFolder: (com.lx.manager.core.storage.Entry) -> Unit,
    onOpenCategory: (CategoryKind) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val c = Arke.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Text(
            text = tr("浏览"),
            style = MaterialTheme.typography.labelLarge,
            color = c.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        volumes.forEach { entry ->
            DrawerRow(
                icon = { ArkeEntryIcon(entry = entry, modifier = Modifier.size(22.dp)) },
                label = entry.name,
                onClick = { onOpenFolder(entry) },
            )
        }
        Spacer(Modifier.height(8.dp))
        DRAWER_CATEGORIES.forEach { kind ->
            DrawerRow(
                icon = {
                    Icon(
                        painter = painterResource(kind.iconRes),
                        contentDescription = null,
                        tint = c.signal,
                        modifier = Modifier.size(22.dp),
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
                    modifier = Modifier.size(22.dp),
                )
            },
            label = tr("下载"),
            onClick = onOpenDownloads,
        )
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

/** 分类结果页：全屏覆盖在浏览器之上，关闭后列表滚动位置不变。 */
@Composable
internal fun CategoryPage(
    kind: CategoryKind,
    viewModel: BrowserViewModel,
    paneId: Int,
    onClose: () -> Unit,
    onPreview: (com.lx.manager.core.storage.Entry) -> Unit,
) {
    val c = Arke.colors
    var loading by remember(kind) { mutableStateOf(true) }
    var indexCount by remember(kind) { mutableStateOf(-1) }
    var hits by remember(kind) { mutableStateOf<List<SearchResultItem>>(emptyList()) }

    LaunchedEffect(kind) {
        loading = true
        indexCount = ArkeNative.indexStatus()?.count ?: -1
        hits = viewModel.categoryHits(kind)
        loading = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = c.ground) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_arrow_left),
                        contentDescription = "返回",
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
                            loading -> "正在从索引读取…"
                            indexCount < 0 -> "全盘索引不可用"
                            hits.isEmpty() -> "没有找到${kind.title}"
                            else -> hits.size.toString() + tr(" 项 · 已索引 ") + indexCount.toString() + tr(" 项")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!loading) {
                    val scope = rememberCoroutineScope()
                    ArkeTextButton(text = tr("刷新"), onClick = {
                        scope.launch {
                            loading = true
                            indexCount = ArkeNative.indexStatus()?.count ?: -1
                            hits = viewModel.categoryHits(kind)
                            loading = false
                        }
                    })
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

                hits.isEmpty() -> CategoryEmptyState(kind, indexCount, onOpenSearch = {
                    onClose()
                    viewModel.openSearch(paneId)
                })

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(hits, key = { index, item -> "${item.entry.node.key}#$index" }) { _, item ->
                        SearchHitRow(item = item, query = "", onClick = {
                            val entry = item.entry
                            if (entry.isDirectory) {
                                val file = (entry.node as? LocalNode)?.file ?: return@SearchHitRow
                                onClose()
                                viewModel.jumpTo(paneId, Place.Folder(LocalNode(file)))
                            } else {
                                onClose()
                                onPreview(entry)
                            }
                        })
                    }
                }
            }
        }
    }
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
