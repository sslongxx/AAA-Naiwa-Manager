package com.lx.manager.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.i18n.UiLang
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.prefs.AppLanguage
import com.lx.manager.core.prefs.ListDensity
import com.lx.manager.core.prefs.PdfReaderChoice
import com.lx.manager.core.prefs.ToolbarAction
import com.lx.manager.core.prefs.UiScale
import com.lx.manager.core.prefs.ViewMode
import com.lx.manager.core.Branding
import com.lx.manager.core.prefs.WallpaperScrim
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeAccent
import com.lx.manager.ui.theme.ArkeCard
import com.lx.manager.ui.theme.ArkeCardHeading
import com.lx.manager.ui.theme.ArkeHairline
import com.lx.manager.ui.theme.ArkeSecondaryButton
import com.lx.manager.ui.theme.ArkeSegmented
import com.lx.manager.ui.theme.ArkeSettingRow
import com.lx.manager.ui.theme.ArkeSwitch
import com.lx.manager.ui.theme.ArkeTextButton
import com.lx.manager.ui.theme.ThemeMode
import com.lx.manager.ui.theme.buildArkeColors
import com.lx.manager.ui.theme.prefersDark
import com.lx.manager.ui.theme.rememberWallpaper
import com.lx.manager.core.i18n.trF

/** 设置页展示的全部取值；由根界面从偏好与会话状态里读出。 */
data class SettingsValues(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val accentId: String = ArkeAccent.default.id,
    val uiScale: UiScale = UiScale.STANDARD,
    val listDensity: ListDensity = ListDensity.STANDARD,
    val defaultView: ViewMode = ViewMode.LIST,
    val showHidden: Boolean = false,
    val showThumbnails: Boolean = true,
    val showFolderSizes: Boolean = false,
    val tabletAutoDual: Boolean = false,
    val toolbarActions: List<ToolbarAction> = ToolbarAction.defaultList,
    val isTablet: Boolean = false,
    val pdfReader: PdfReaderChoice = PdfReaderChoice.QINGYUE,
    val indexScanning: Boolean = false,
    val indexStatus: String = "",
    val remoteCount: Int = 0,
    /** 远程缓存（cache/remote）当前占用的字节数。 */
    val remoteCacheBytes: Long = 0,
    val wallpaperPath: String? = null,
    val wallpaperScrim: WallpaperScrim = WallpaperScrim.default,
    val versionName: String = "0.22.1",
)

@Composable
internal fun SettingsSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = Arke.colors.ink,
        modifier = modifier.padding(bottom = 2.dp),
    )
}

/** 外观：主题模式、强调色、界面字号与列表密度。 */
@Composable
internal fun AppearanceSection(
    values: SettingsValues,
    systemDark: Boolean,
    onModeChange: (ThemeMode) -> Unit,
    onAccentChange: (String) -> Unit,
    onUiScaleChange: (UiScale) -> Unit,
    onListDensityChange: (ListDensity) -> Unit,
    onPickWallpaper: () -> Unit,
    onRemoveWallpaper: () -> Unit,
    onWallpaperScrimChange: (WallpaperScrim) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
) {
    val c = Arke.colors
    val accent = ArkeAccent.byId(values.accentId)
    val dark = values.mode.prefersDark(systemDark)

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArkeCardHeading(tr("主题模式"))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThemeMode.entries.forEach { option ->
                    val selected = option == values.mode
                    val previewDark = option.prefersDark(systemDark)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onModeChange(option) },
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ThemePreviewTile(
                            dark = previewDark,
                            gray = option == ThemeMode.GRAY,
                            accent = accent,
                            selected = selected,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = tr(option.label),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) c.ink else c.muted,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
            Text(
                text = tr("浅色与深色沿用原版 Arke 的配色；深灰是较柔和的灰底暗色方案，适合长时间看图或亮环境。标签页、纸页与选中底色会一起切换。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    WallpaperCard(
        path = values.wallpaperPath,
        scrim = values.wallpaperScrim,
        onPick = onPickWallpaper,
        onRemove = onRemoveWallpaper,
        onScrimChange = onWallpaperScrimChange,
    )

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArkeCardHeading(tr("强调色") + " · " + tr(accent.label))
            val entries = ArkeAccent.entries
            entries.chunked(5).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    row.forEach { item ->
                        val selected = item.id == values.accentId
                        val swatch = Color(if (dark) item.dark else item.swatch)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onAccentChange(item.id) },
                                )
                                .semantics { contentDescription = tr(item.label) }
                                .padding(5.dp)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) c.signal else c.line,
                                    shape = CircleShape,
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(swatch),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arke_check),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = tr("选中行、进度条与主要按钮会换用强调色；文字对比度按浅色 / 深色 / 深灰分别校正。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArkeCardHeading(trF("界面字号 · %1\$s%%", values.uiScale.percent))
            ArkeSegmented(
                options = UiScale.entries,
                selected = values.uiScale,
                onSelect = onUiScaleChange,
                label = { tr(it.label) },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.wash)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(tr("示例"), style = MaterialTheme.typography.labelSmall, color = c.muted)
                Text(
                    text = tr("2026 旅行照片"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.ink,
                )
                Text(
                    text = tr("2.4 MB · 2026年12月20日"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
            Text(
                text = tr("相对系统字体大小缩放（小 85% · 标准 100% · 大 115% · 特大 130%）；只改文字，图标与间距保持不变。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArkeCardHeading(tr("列表密度") + " · " + tr(values.listDensity.label))
            ArkeSegmented(
                options = ListDensity.entries,
                selected = values.listDensity,
                onSelect = onListDensityChange,
                label = { tr(it.label) },
            )
            Text(
                text = tr("调整列表的行高、图标大小与网格列宽；紧凑更密，舒适留白更多。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArkeCardHeading(tr("语言"))
            ArkeSegmented(
                options = AppLanguage.entries,
                selected = values.language,
                onSelect = onLanguageChange,
                label = { if (UiLang.english) it.enLabel else it.zhLabel },
            )
            Text(
                text = tr("初步英文适配覆盖主界面、设置、压缩与 APK 预览等常用页面；其余页面会逐步补齐。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }
}

/** 浏览：默认视图、隐藏文件、缩略图与平板双栏。 */
@Composable
internal fun BrowsingSection(
    values: SettingsValues,
    onDefaultViewChange: (ViewMode) -> Unit,
    onShowHiddenChange: (Boolean) -> Unit,
    onShowThumbnailsChange: (Boolean) -> Unit,
    onShowFolderSizesChange: (Boolean) -> Unit,
    onTabletAutoDualChange: (Boolean) -> Unit,
    onToolbarActionsChange: (List<ToolbarAction>) -> Unit,
) {
    val c = Arke.colors
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArkeCardHeading(tr("默认视图"))
            ArkeSegmented(
                options = ViewMode.entries,
                selected = values.defaultView,
                onSelect = onDefaultViewChange,
                label = { tr(it.label) },
            )
            Text(
                text = tr("没有单独记住视图的文件夹沿用默认视图；在文件夹的「更多」菜单里切换视图只影响那个文件夹。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
            ArkeHairline(modifier = Modifier.padding(vertical = 2.dp))
            ArkeSettingRow(
                title = tr("显示隐藏文件"),
                description = tr("显示以「.」开头的文件与文件夹"),
                trailing = {
                    ArkeSwitch(
                        checked = values.showHidden,
                        onCheckedChange = onShowHiddenChange,
                        contentDescription = tr("显示隐藏文件"),
                    )
                },
            )
            ArkeSettingRow(
                title = tr("显示缩略图"),
                description = tr("为图片、视频、PDF 与文件夹生成缩略图；关闭可省去解码开销"),
                trailing = {
                    ArkeSwitch(
                        checked = values.showThumbnails,
                        onCheckedChange = onShowThumbnailsChange,
                        contentDescription = tr("显示缩略图"),
                    )
                },
            )
            ArkeSettingRow(
                title = tr("显示文件夹大小"),
                description = tr("在列表与网格中异步统计并显示文件夹总大小；首次进入目录时会稍慢，默认关闭"),
                trailing = {
                    ArkeSwitch(
                        checked = values.showFolderSizes,
                        onCheckedChange = onShowFolderSizesChange,
                        contentDescription = tr("显示文件夹大小"),
                    )
                },
            )
        }
    }

    if (values.isTablet) {
        ArkeCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ArkeCardHeading(tr("平板布局"))
                ArkeSettingRow(
                    title = tr("平板默认双栏"),
                    description = tr("开启后平板启动时进入双栏；手动切换后会被会话记住，不会反复打开。"),
                    trailing = {
                        ArkeSwitch(
                            checked = values.tabletAutoDual,
                            onCheckedChange = onTabletAutoDualChange,
                            contentDescription = tr("平板默认双栏"),
                        )
                    },
                )
                Text(
                    text = tr("双栏在宽屏下左右并排，手机竖屏上下分栏；宽屏下设置页也会改为左侧导航、右侧内容。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.subtle,
                )
            }
        }
    }

    ToolbarSettingsCard(
        selected = values.toolbarActions,
        onChange = onToolbarActionsChange,
    )
}

/** 顶栏工具栏自定义：像原版 Arke 的布局编辑器那样隐藏不用的按钮，但手机端以勾选代替拖拽。 */
@Composable
private fun ToolbarSettingsCard(
    selected: List<ToolbarAction>,
    onChange: (List<ToolbarAction>) -> Unit,
) {
    val c = Arke.colors
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArkeCardHeading(trF("顶栏工具栏 · 已选 %1\$s/%2\$s", selected.size, ToolbarAction.MAX_VISIBLE))
            Text(
                text = trF("选择显示在顶栏右侧的按钮，最多 %1\$s 个。未勾选的功能仍可在「更多」菜单里使用，「更多」始终保留。", ToolbarAction.MAX_VISIBLE),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolbarAction.entries.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { action ->
                            val on = action in selected
                            val canToggle = on || selected.size < ToolbarAction.MAX_VISIBLE
                            val shape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (on) c.signalWash else Color.Transparent)
                                    .border(1.dp, if (on) c.signal else c.line, shape)
                                    .toggleable(
                                        value = on,
                                        enabled = canToggle,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            onChange(if (on) selected - action else selected + action)
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (on) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arke_check),
                                        contentDescription = null,
                                        tint = c.signal,
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .border(1.dp, c.lineStrong, RoundedCornerShape(3.dp)),
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr(action.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (canToggle) c.ink else c.disabled,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** 工具：PDF 阅读器、全盘索引、授权文件夹与网络位置。 */
@Composable
internal fun ToolsSection(
    values: SettingsValues,
    onPdfReaderChange: (PdfReaderChoice) -> Unit,
    onRebuildIndex: () -> Unit,
    onOpenTree: () -> Unit,
    onOpenRemotes: () -> Unit,
    onClearRemoteCache: () -> Unit,
) {
    val c = Arke.colors
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArkeCardHeading(tr("PDF 阅读器"))
            ArkeSegmented(
                options = PdfReaderChoice.entries,
                selected = values.pdfReader,
                onSelect = onPdfReaderChange,
                label = { tr(it.label) },
            )
            Text(
                text = tr(values.pdfReader.description) + tr("。选择后，下次打开 PDF 时生效。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ArkeCardHeading(tr("全盘索引"))
            ArkeSettingRow(
                title = if (values.indexScanning) tr("正在建立索引…") else tr("全盘搜索索引"),
                description = values.indexStatus.ifEmpty { tr("索引准备中…") },
                trailing = {
                    ArkeSecondaryButton(
                        text = tr("重建"),
                        onClick = onRebuildIndex,
                        enabled = !values.indexScanning,
                    )
                },
            )
            Text(
                text = tr("索引由系统后台定期维护；新建或移动大量文件后可手动重建，重建期间旧索引仍可搜索。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ArkeCardHeading(tr("存储与网络"))
            ArkeSettingRow(
                title = tr("授权文件夹"),
                description = tr("通过系统文件选择器授权一个 SAF 目录，只在授权范围内读写"),
                trailing = { ArkeSecondaryButton(text = tr("选择…"), onClick = onOpenTree) },
            )
            ArkeHairline()
            ArkeSettingRow(
                title = tr("网络位置"),
                description = if (values.remoteCount > 0) {
                    trF("已保存 %1\$s 个连接（SFTP / WebDAV / FTP）", values.remoteCount)
                } else {
                    tr("SFTP / WebDAV / FTP，连接与密码只保存在本机")
                },
                trailing = { ArkeSecondaryButton(text = tr("管理…"), onClick = onOpenRemotes) },
            )
            ArkeHairline()
            val cacheContext = androidx.compose.ui.platform.LocalContext.current
            ArkeSettingRow(
                title = tr("远程缓存"),
                description = if (values.remoteCacheBytes > 0) {
                    trF(
                        "已占用 %1\$s · 清理会删除已缓存的远程文件与上传临时文件",
                        android.text.format.Formatter.formatShortFileSize(cacheContext, values.remoteCacheBytes),
                    )
                } else {
                    tr("暂无缓存；浏览或预览远程文件时会自动建立")
                },
                trailing = {
                    ArkeSecondaryButton(
                        text = tr("清理"),
                        onClick = onClearRemoteCache,
                        enabled = values.remoteCacheBytes > 0,
                    )
                },
            )
        }
    }
}

/** 关于：版本、更新说明与开源许可。 */
@Composable
internal fun AboutSection(
    values: SettingsValues,
    onOpenAbout: () -> Unit,
) {
    val c = Arke.colors
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArkeCardHeading(tr("版本"))
            Text(
                text = "${Branding.appName()} ${values.versionName}",
                style = MaterialTheme.typography.bodyLarge,
                color = c.ink,
            )
            Text(
                text = trF("%1\$s：Unofficial Android port of Arke. 配色、字体规则、文件图标与界面图标来自 Koimsurai/Arke（AGPL-3.0）；", Branding.APP_NAME) +
                    tr("轻阅版 PDF 阅读器来自 sslongxx/qingyue（MIT）。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
            Spacer(Modifier.height(2.dp))
            Row {
                ArkeSecondaryButton(text = tr("更新说明"), onClick = onOpenAbout)
                Spacer(Modifier.width(8.dp))
                var showGuide by remember { mutableStateOf(false) }
                ArkeSecondaryButton(text = tr("使用指南"), onClick = { showGuide = true })
                if (showGuide) GuideDialog(onDismiss = { showGuide = false })
            }
        }
    }

    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ArkeCardHeading(tr("开源许可"))
            Text(
                text = tr("本应用以 AGPL-3.0-only 发布；上游 Arke 内核与素材保留原许可。详见仓库的 LICENSE、NOTICE 与 THIRD_PARTY_NOTICES.md。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}

/** 背景图：可选的内置默认图（仅奶蛙版）+ 可选的自定义图片，遮罩浓度与预览。 */
@Composable
private fun WallpaperCard(
    path: String?,
    scrim: WallpaperScrim,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    onScrimChange: (WallpaperScrim) -> Unit,
) {
    val c = Arke.colors
    val preview = rememberWallpaper(path)
    val custom = path != null
    val hasDefault = Branding.HAS_DEFAULT_WALLPAPER
    val heading = when {
        custom -> tr("背景图 · 自定义")
        hasDefault -> tr("背景图 · 默认")
        else -> tr("背景图")
    }
    ArkeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArkeCardHeading(heading)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.wash),
                contentAlignment = Alignment.Center,
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = tr("当前背景图预览"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // 预览上的纸色遮罩，模拟列表区域的效果。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(c.paper.copy(alpha = scrim.alpha)),
                    )
                    Text(
                        text = tr("列表区域预览") + " · " + tr(scrim.label),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.ink,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.overlay.copy(alpha = 0.88f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_view_photos),
                        contentDescription = null,
                        tint = c.subtle,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ArkeSecondaryButton(text = if (custom) tr("更换图片") else tr("选择图片"), onClick = onPick)
                if (custom) {
                    ArkeTextButton(text = if (hasDefault) tr("恢复默认") else tr("移除"), danger = true, onClick = onRemove)
                }
            }
            if (preview != null) {
                ArkeCardHeading(tr("背景明显度") + " · " + tr(scrim.label))
                ArkeSegmented(
                    options = WallpaperScrim.entries,
                    selected = scrim,
                    onSelect = onScrimChange,
                    label = { tr(it.label) },
                )
            }
            Text(
                text = when {
                    custom && hasDefault ->
                        tr("可随时换成自己的图片：图片会复制到应用私有目录，不会上传。仅显示在文件列表区域，不影响顶部工具栏与底部操作栏；恢复默认后回到内置背景。")
                    custom ->
                        tr("可随时换成自己的图片：图片会复制到应用私有目录，不会上传。「明显」更容易看到图片，「柔和」更多保留纸面底色，文字始终压在遮罩之上。仅显示在文件列表区域，不影响顶部工具栏与底部操作栏；移除后恢复纯纸面。")
                    hasDefault ->
                        tr("当前是内置默认背景；也可以换成自己的图片（复制到应用私有目录，不会上传）。「明显」更容易看到图片，「柔和」更多保留纸面底色，文字始终压在遮罩之上。仅显示在文件列表区域，不影响顶部工具栏与底部操作栏。")
                    else ->
                        tr("给文件列表选一张背景图，图片会复制到应用私有目录，不会上传；不影响顶部工具栏与底部操作栏。")
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.subtle,
            )
        }
    }
}

/** 设置里的主题小预览：一块迷你窗口（frame + paper + 选中行）。 */
@Composable
private fun ThemePreviewTile(
    dark: Boolean,
    gray: Boolean,
    accent: ArkeAccent,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = buildArkeColors(dark, accent, gray)
    val outer = if (selected) Arke.colors.signal else Arke.colors.line
    Box(
        modifier = modifier
            .aspectRatio(1.35f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.ground)
            .border(if (selected) 2.dp else 1.dp, outer, RoundedCornerShape(8.dp))
            .padding(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .background(colors.paper),
        ) {
            Column(
                modifier = Modifier
                    .width(16.dp)
                    .fillMaxSize()
                    .background(colors.ground)
                    .padding(top = 5.dp, start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .background(colors.signal, CircleShape),
                )
                Box(
                    Modifier
                        .height(2.dp)
                        .fillMaxWidth()
                        .padding(end = 4.dp)
                        .background(colors.subtle, RoundedCornerShape(1.dp)),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 5.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .background(colors.selectedRow, RoundedCornerShape(2.dp)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.8f)
                        .height(3.dp)
                        .background(colors.muted, RoundedCornerShape(1.5.dp)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.62f)
                        .height(3.dp)
                        .background(colors.muted.copy(alpha = colors.muted.alpha * 0.7f), RoundedCornerShape(1.5.dp)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.72f)
                        .height(3.dp)
                        .background(colors.muted.copy(alpha = colors.muted.alpha * 0.7f), RoundedCornerShape(1.5.dp)),
                )
            }
        }
    }
}
