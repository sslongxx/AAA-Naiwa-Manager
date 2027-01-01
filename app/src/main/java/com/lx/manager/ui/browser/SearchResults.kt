package com.lx.manager.ui.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.files.hasContentTerm
import com.lx.manager.core.files.isFilterToken
import com.lx.manager.core.files.queryPendingFilterTerms
import com.lx.manager.core.files.queryTokens
import com.lx.manager.core.storage.Entry
import com.lx.manager.ui.icons.ArkeEntryIcon
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeTextButton
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

@Composable
internal fun SearchPane(
    state: PaneUiState,
    ui: BrowserUiState,
    viewModel: BrowserViewModel,
    paneId: Int,
    onEntryClick: (Entry) -> Unit,
    onSearchHitClick: (SearchResultItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SearchChipRow(
            query = state.query,
            global = state.searchGlobal,
            recursive = state.recursive,
            onGlobalChange = { viewModel.setGlobal(paneId, it) },
            onRecursiveChange = { viewModel.setRecursive(paneId, it) },
            onQueryChange = { viewModel.setQuery(paneId, it) },
        )
        if (state.query.isBlank() && ui.searchHistory.isNotEmpty()) {
            SearchHistoryRow(
                history = ui.searchHistory,
                onPick = { viewModel.setQuery(paneId, it) },
                onClear = viewModel::clearSearchHistory,
            )
        }
        if (state.searchGlobal) {
            GlobalSearchResults(
                state = state,
                ui = ui,
                onRebuild = viewModel::rebuildIndex,
                onSearchHitClick = onSearchHitClick,
                onQueryChange = { viewModel.setQuery(paneId, it) },
                modifier = Modifier.weight(1f),
            )
        } else if (state.recursive) {
            RecursiveResults(
                state = state,
                onSearchHitClick = onSearchHitClick,
                onQueryChange = { viewModel.setQuery(paneId, it) },
                modifier = Modifier.weight(1f),
            )
        } else {
            CurrentFolderFilter(
                state = state,
                viewModel = viewModel,
                paneId = paneId,
                onEntryClick = onEntryClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GlobalSearchResults(
    state: PaneUiState,
    ui: BrowserUiState,
    onRebuild: () -> Unit,
    onSearchHitClick: (SearchResultItem) -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(indexStatusLine(ui))
                        if (ui.indexRootsLabel.isNotEmpty()) append(trF(" · 覆盖 %1\$s", ui.indexRootsLabel))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.muted,
                )
                if (state.query.isNotBlank() && !hasContentTerm(state.query)) {
                    Text(
                        text = if (state.searchRunning) {
                            tr("正在查找…")
                        } else {
                            trF("命中 %1\$s 项", state.searchMatched)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Arke.colors.muted,
                    )
                }
            }
            ArkeTextButton(text = tr("重建索引"), onClick = onRebuild)
        }
        if (state.query.isNotBlank()) {
            if (hasContentTerm(state.query)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = tr("全盘索引只匹配文件名和条件，不读文件内容。"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Arke.colors.muted,
                    )
                    Text(
                        text = tr("要按内容找，请关掉「全盘搜索」并打开「包含子文件夹」，在当前文件夹里搜。"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Arke.colors.signal,
                    )
                }
            } else if (state.searchTruncated || state.searchMatched > state.searchHits.size) {
                Text(
                    text = trF("只列出前 %1\$s 项，关键词再具体一些可以缩小范围", state.searchHits.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
            }
        }

        val contentTerm = state.query.isNotBlank() && hasContentTerm(state.query)
        when {
            state.query.isBlank() -> GlobalSearchHint(
                indexRootsLabel = ui.indexRootsLabel,
                modifier = Modifier.fillMaxSize(),
            )

            contentTerm -> Box(Modifier.fillMaxSize())

            state.searchHits.isNotEmpty() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(
                    state.searchHits,
                    key = { index, item -> "${item.entry.node.key}#$index" },
                ) { _, item ->
                    SearchHitRow(item = item, query = state.query, onClick = { onSearchHitClick(item) })
                }
            }

            state.searchRunning -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LinearProgressIndicator(
                    color = Arke.colors.signal,
                    trackColor = Arke.colors.wash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            }

            else -> SearchEmptyState(
                query = state.query,
                indexScanning = ui.indexScanning,
                hint = tr("换个文件名关键词试试；全盘索引只匹配名称和筛选条件，不搜文件内容。"),
                onQueryChange = onQueryChange,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun GlobalSearchHint(indexRootsLabel: String, modifier: Modifier = Modifier) {
    val c = Arke.colors
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arke_search),
            contentDescription = null,
            tint = c.subtle,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(tr("全盘即输即搜"), style = MaterialTheme.typography.titleSmall, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            text = trF("在%1\$s里按文件名搜索，输入即出结果；支持拼音首字母、模糊匹配和条件筛选：", indexRootsLabel.ifEmpty { tr("本机存储") }),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "ext:pdf   type:image   size:>10mb\ndm:today   file:   folder:",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = c.signal,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("冒号后带空格也能识别（例如 size: > 10mb）；大小、时间也可直接点上方芯片。"),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("索引保存在应用目录里，下次打开直接可用；文件有变化时可点右上角「重建索引」。content: 内容搜索请在「包含子文件夹」里用。"),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
    }
}

@Composable
private fun CurrentFolderFilter(
    state: PaneUiState,
    viewModel: BrowserViewModel,
    paneId: Int,
    onEntryClick: (Entry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Text(
                text = buildString {
                    append(trF("筛选结果 %1\$s / %2\$s 项", state.visibleEntries.size, state.entries.size))
                    if (state.query.isBlank()) append(tr(" · 输入名称或 ext:pdf 等条件"))
                    if (state.similarCount > 0) append(trF(" · 其中 %1\$s 项为近似匹配", state.similarCount))
                },
                style = MaterialTheme.typography.labelSmall,
                color = Arke.colors.muted,
            )
            if (hasContentTerm(state.query)) {
                Text(
                    text = tr("content: 内容搜索需要打开「包含子文件夹」"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.signal,
                )
            }
        }
        if (state.visibleEntries.isEmpty() && state.query.isNotBlank()) {
            SearchEmptyState(
                query = state.query,
                onQueryChange = { viewModel.setQuery(paneId, it) },
                modifier = Modifier.weight(1f),
            )
        } else {
            EntryList(
                entries = state.visibleEntries,
                selectedKeys = state.selectedKeys,
                active = true,
                modifier = Modifier.weight(1f),
                highlightQuery = state.query,
                onClick = onEntryClick,
                onLongClick = { entry ->
                    if (!entry.requiresAllFilesAccess) viewModel.toggleSelection(paneId, entry)
                },
            )
        }
    }
}

@Composable
private fun RecursiveResults(
    state: PaneUiState,
    onSearchHitClick: (SearchResultItem) -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.query.isBlank()) {
        SearchHint(modifier = modifier)
        return
    }
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Text(
                text = buildString {
                    append(if (state.searchRunning) tr("正在搜索 · ") else tr("搜索完成 · "))
                    append(trF("已扫描 %1\$s 项 · 命中 %2\$s 项", state.searchScanned, state.searchMatched))
                },
                style = MaterialTheme.typography.labelSmall,
                color = Arke.colors.muted,
            )
            if (state.searchFromSaf) {
                Text(
                    text = tr("SAF 目录 / 网络位置：按名称和筛选条件搜索，不支持 content: 内容搜索"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.muted,
                )
            }
            if (state.searchErrors > 0) {
                Text(
                    text = trF("有 %1\$s 个目录读取失败，已跳过", state.searchErrors),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.muted,
                )
            }
            if (state.searchTruncated || state.searchMatched > state.searchHits.size) {
                Text(
                    text = trF("只列出前 %1\$s 项，关键词再具体一些可以缩小范围", state.searchHits.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arke.colors.muted,
                )
            }
        }
        when {
            state.searchHits.isNotEmpty() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(
                    state.searchHits,
                    key = { index, item -> "${item.entry.node.key}#$index" },
                ) { _, item ->
                    SearchHitRow(item = item, query = state.query, onClick = { onSearchHitClick(item) })
                }
            }

            state.searchRunning -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LinearProgressIndicator(
                    color = Arke.colors.signal,
                    trackColor = Arke.colors.wash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            }

            else -> SearchEmptyState(
                query = state.query,
                onQueryChange = onQueryChange,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SearchHint(modifier: Modifier = Modifier) {
    val c = Arke.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arke_search),
            contentDescription = null,
            tint = c.subtle,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(tr("搜索当前文件夹及子文件夹"), style = MaterialTheme.typography.titleSmall, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("直接输入名称即可，支持拼音首字母和多个词；也可以加条件："),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("ext:pdf   type:image   size:>10mb\ndm:today   file:   folder:   content:关键词"),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = c.signal,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("content: 会读取本地文件内容，SAF 目录不支持；关掉「包含子文件夹」则只在当前目录筛选。"),
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SearchHitRow(
    item: SearchResultItem,
    query: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val c = Arke.colors
    val entry = item.entry
    val location = if (item.relativePath.isNotEmpty() && item.relativePath != entry.name) {
        item.relativePath
    } else {
        entrySubtitle(entry).orEmpty()
    }
    val context = LocalContext.current
    val tokens = remember(query) { highlightTokens(query) }
    val highlightColor = c.signal
    val nameText = remember(entry.name, tokens, highlightColor) {
        buildHighlighted(entry.name, tokens, highlightColor)
    }
    val snippetText = remember(item.snippet, tokens, highlightColor) {
        val raw = item.snippet?.trim().orEmpty()
        if (raw.isEmpty()) null else buildHighlighted(raw, tokens, highlightColor)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (canThumbnail(entry, folders = false)) {
                EntryThumb(
                    entry = entry,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } else {
                ArkeEntryIcon(entry = entry, size = 30.dp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nameText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (entry.isDirectory) FontWeight.Medium else FontWeight.Normal,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (location.isNotEmpty()) {
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
            if (snippetText != null) {
                Text(
                    text = snippetText,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val sizeBytes = entry.sizeBytes
        if (!entry.isDirectory && sizeBytes != null && sizeBytes >= 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = android.text.format.Formatter.formatShortFileSize(context, sizeBytes),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = c.muted,
                maxLines = 1,
            )
        }
    }
}

/**
 * 搜索无结果的空状态：区分「只有条件、没有名称词」与「名称搜不到」两种情况；
 * 带上查询里的条件词（可点掉、可一键清空），条件太严格时不必重新输入；
 * 索引还在建立时补一句说明，避免误以为真的没有。
 */
@Composable
internal fun SearchEmptyState(
    query: String,
    modifier: Modifier = Modifier,
    indexScanning: Boolean = false,
    hint: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
) {
    val c = Arke.colors
    val tokens = remember(query) { queryTokens(query) }
    val filters = remember(tokens) { tokens.filter { isFilterToken(it) } }
    val pending = remember(query) { queryPendingFilterTerms(query) }
    val filterOnly = tokens.isNotEmpty() && filters.size == tokens.size
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arke_search),
            contentDescription = null,
            tint = c.subtle,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (filterOnly) tr("没有符合这些条件的文件") else tr("没有匹配的项"),
            style = MaterialTheme.typography.titleSmall,
            color = c.ink,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = when {
                pending.isNotEmpty() -> tr("条件还没写完，例如 size:>10mb、type:image。")
                filterOnly -> tr("条件可能太严格。点下面的条件可以去掉，或清空条件重新搜索。")
                hint != null -> hint
                else -> tr("换个关键词，或者打开「包含子文件夹」搜索更深一层。")
            },
            style = MaterialTheme.typography.bodySmall,
            color = c.muted,
        )
        if (indexScanning) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("索引仍在建立中，完成后结果可能更多。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
        if (onQueryChange != null && filters.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                filters.forEach { term ->
                    FilterChip(
                        selected = true,
                        onClick = {
                            onQueryChange(tokens.filterNot { it.equals(term, ignoreCase = true) }.joinToString(" "))
                        },
                        label = { Text(term) },
                        trailingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_arke_close),
                                contentDescription = tr("去掉这个条件"),
                                tint = c.ink,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.signalWash,
                            selectedLabelColor = c.ink,
                        ),
                    )
                }
            }
            ArkeTextButton(
                text = tr("清空条件"),
                onClick = {
                    onQueryChange(tokens.filterNot { isFilterToken(it) }.joinToString(" "))
                },
            )
        }
    }
}
