package com.lx.manager.ui.browser

import com.lx.manager.core.i18n.tr

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.files.hasQueryToken
import com.lx.manager.core.files.queryTokens
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeTextButton

/**
 * 类型芯片（每次组合时取文案，切换语言后立即跟着变）。
 * 条件词是 arke-core 的查询语法，与语言无关。
 */
private fun typeChips(): List<Pair<String, String>> = listOf(
    tr("图片") to "type:image",
    tr("文档") to "type:document",
    tr("视频") to "type:video",
    tr("音频") to "type:audio",
    tr("代码") to "type:code",
    tr("压缩包") to "type:archive",
    tr("文件夹") to "type:folder",
)

/** 「大小」芯片的预设（对应 size: 语法，点一下就能用，不用记写法）。 */
private fun sizePresets(): List<Pair<String, String>> = listOf(
    tr("空文件") to "size:empty",
    tr("大于 1 MB") to "size:>1mb",
    tr("大于 10 MB") to "size:>10mb",
    tr("大于 100 MB") to "size:>100mb",
    tr("大于 1 GB") to "size:>1gb",
)

/** 「时间」芯片的预设（对应 dm: 语法）。 */
private fun datePresets(): List<Pair<String, String>> = listOf(
    tr("今天") to "dm:today",
    tr("昨天") to "dm:yesterday",
    tr("本周") to "dm:thisweek",
    tr("本月") to "dm:thismonth",
    tr("今年") to "dm:thisyear",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchTopBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val c = Arke.colors
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = c.ground,
            navigationIconContentColor = c.ink,
            actionIconContentColor = c.ink,
        ),
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_arke_arrow_left),
                    contentDescription = tr("退出搜索"),
                    tint = c.ink,
                )
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.subtle)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = c.signal,
                ),
            )
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_close),
                        contentDescription = tr("清空搜索词"),
                        tint = c.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    )
}

/** 双栏模式下嵌在某个栏里的紧凑搜索栏。 */
@Composable
internal fun PaneSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val c = Arke.colors
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_arke_arrow_left),
                contentDescription = tr("退出搜索"),
                tint = c.ink,
            )
        }
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = c.subtle) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.ink),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = c.signal,
            ),
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    painter = painterResource(R.drawable.ic_arke_close),
                    contentDescription = tr("清空搜索词"),
                    tint = c.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun SearchChipRow(
    query: String,
    global: Boolean,
    recursive: Boolean,
    onGlobalChange: (Boolean) -> Unit,
    onRecursiveChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
) {
    val tokens = remember(query) { queryTokens(query) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val chipColors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = Arke.colors.muted,
            selectedContainerColor = Arke.colors.signalWash,
            selectedLabelColor = Arke.colors.ink,
        )
        FilterChip(
            selected = global,
            onClick = { onGlobalChange(!global) },
            label = { Text(tr("全盘搜索")) },
            colors = chipColors,
        )
        FilterChip(
            selected = recursive && !global,
            onClick = { onRecursiveChange(!recursive) },
            enabled = !global,
            label = { Text(tr("包含子文件夹")) },
            colors = chipColors,
        )
        PresetFilterChip(
            label = tr("大小"),
            active = tokens.any { it.startsWith("size:", ignoreCase = true) },
            tokens = tokens,
            prefixes = listOf("size:"),
            presets = sizePresets(),
            onQueryChange = onQueryChange,
        )
        PresetFilterChip(
            label = tr("时间"),
            active = tokens.any {
                it.startsWith("dm:", ignoreCase = true) || it.startsWith("datemodified:", ignoreCase = true)
            },
            tokens = tokens,
            prefixes = listOf("dm:", "datemodified:"),
            presets = datePresets(),
            onQueryChange = onQueryChange,
        )
        typeChips().forEach { (label, token) ->
            val active = hasQueryToken(query, token)
            FilterChip(
                selected = active,
                onClick = {
                    val next = if (active) {
                        tokens.filterNot { it.equals(token, ignoreCase = true) }
                    } else {
                        tokens + token
                    }
                    onQueryChange(next.joinToString(" "))
                },
                label = { Text(label) },
                colors = chipColors,
            )
        }
    }
}

/**
 * 带下拉预设的条件芯片（大小 / 时间）：点开选一项即写入查询，再点同项取消；
 * 同类条件互斥（替换掉已有的 `size:` / `dm:` 词），其他条件与名称词保持不动。
 */
@Composable
private fun PresetFilterChip(
    label: String,
    active: Boolean,
    tokens: List<String>,
    prefixes: List<String>,
    presets: List<Pair<String, String>>,
    onQueryChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = Color.Transparent,
        labelColor = Arke.colors.muted,
        selectedContainerColor = Arke.colors.signalWash,
        selectedLabelColor = Arke.colors.ink,
    )
    Box {
        FilterChip(
            selected = active,
            onClick = { expanded = true },
            label = { Text(label) },
            colors = colors,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            presets.forEach { (text, token) ->
                val chosen = tokens.any { it.equals(token, ignoreCase = true) }
                DropdownMenuItem(
                    text = { Text(text) },
                    trailingIcon = if (chosen) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.ic_arke_check),
                                contentDescription = null,
                                tint = Arke.colors.signal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        val rest = tokens.filterNot { item ->
                            item.equals(token, ignoreCase = true) ||
                                prefixes.any { item.startsWith(it, ignoreCase = true) }
                        }
                        val next = if (chosen) rest else rest + token
                        onQueryChange(next.joinToString(" "))
                    },
                )
            }
        }
    }
}

@Composable
internal fun SearchHistoryRow(
    history: List<String>,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
) {
    val c = Arke.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tr("最近搜索"),
                style = MaterialTheme.typography.labelMedium,
                color = c.muted,
                modifier = Modifier.weight(1f),
            )
            ArkeTextButton(text = tr("清空"), onClick = onClear)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            history.forEach { item ->
                SuggestionChip(
                    onClick = { onPick(item) },
                    label = {
                        Text(
                            text = item,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}
