package com.lx.manager.ui.browser

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lx.manager.core.files.ChecksumMatch
import com.lx.manager.core.files.FileInspect
import com.lx.manager.core.files.RenamePlan
import com.lx.manager.core.files.RenameRule
import com.lx.manager.core.files.extensionOf
import com.lx.manager.core.files.planBatchRename
import com.lx.manager.core.storage.ConflictDecision
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.task.TaskConflict
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeDialog
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeSecondaryButton
import com.lx.manager.ui.theme.ArkeTextButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

/** 打开批量重命名时拍下的快照：选中的项，以及同级未选中的名字（用来判断冲突）。 */
internal data class BatchTargets(val entries: List<Entry>, val reservedNames: Set<String>)

/** 粘贴遇到同名项时的询问框：保留两者 / 覆盖 / 跳过 / 取消剩余；可勾选后续沿用。 */
@Composable
internal fun ConflictDialog(prompt: TaskConflict, onAnswer: (ConflictDecision?, Boolean) -> Unit) {
    val c = Arke.colors
    var applyAll by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = { onAnswer(null, false) }) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = c.overlay,
            border = BorderStroke(1.dp, c.line),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("目标位置已有同名项目"), style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(
                    text = trF("「%1\$s」已存在（第 %2\$s/%3\$s 项）。要如何处理？", prompt.entryName, prompt.index, prompt.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
                if (prompt.existingIsDirectory) {
                    Text(
                        text = tr("已有的同名项目是文件夹，选「覆盖」会连同里面的内容一起删除。"),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.danger,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { applyAll = !applyAll },
                ) {
                    Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                    Text(tr("后续冲突都这样处理"), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                }
                Spacer(Modifier.height(2.dp))
                ArkePrimaryButton(
                    text = tr("保留两者（自动加序号）"),
                    onClick = { onAnswer(ConflictDecision.KEEP_BOTH, applyAll) },
                    modifier = Modifier.fillMaxWidth(),
                )
                ArkeSecondaryButton(
                    text = tr("覆盖已有项目"),
                    onClick = { onAnswer(ConflictDecision.OVERWRITE, applyAll) },
                    modifier = Modifier.fillMaxWidth(),
                    danger = true,
                )
                ArkeSecondaryButton(
                    text = tr("跳过这一项"),
                    onClick = { onAnswer(ConflictDecision.SKIP, applyAll) },
                    modifier = Modifier.fillMaxWidth(),
                )
                ArkeTextButton(
                    text = tr("取消剩余操作"),
                    onClick = { onAnswer(null, false) },
                    modifier = Modifier.fillMaxWidth(),
                    danger = true,
                )
            }
        }
    }
}

/** 批量重命名：加序号（前缀 + 起始序号 + 位数 + 保留扩展名）或查找替换，带实时预览。 */
@Composable
internal fun BatchRenameDialog(
    entries: List<Entry>,
    reservedNames: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (RenamePlan) -> Unit,
) {
    val c = Arke.colors
    var numberedMode by remember { mutableStateOf(true) }
    var prefix by remember { mutableStateOf("") }
    var startText by remember { mutableStateOf("1") }
    var digitsText by remember { mutableStateOf("3") }
    var keepExtension by remember { mutableStateOf(true) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    val rule: RenameRule = if (numberedMode) {
        RenameRule.Numbered(
            prefix = prefix,
            start = startText.toIntOrNull() ?: 1,
            digits = (digitsText.toIntOrNull() ?: 3).coerceIn(1, 6),
            keepExtension = keepExtension,
        )
    } else {
        RenameRule.Replace(findText, replaceText)
    }
    val plan = remember(entries, rule, reservedNames) { planBatchRename(entries, rule, reservedNames) }
    ArkeDialog(
        onDismissRequest = onDismiss,
        title = trF("批量重命名（%1\$s 项）", entries.size),
        buttons = {
            ArkeTextButton(text = tr("取消"), onClick = onDismiss)
            ArkePrimaryButton(
                text = trF("重命名 %1\$s 项", plan.changedCount),
                enabled = plan.error == null && plan.changedCount > 0,
                onClick = { onConfirm(plan) },
            )
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = numberedMode,
                onClick = { numberedMode = true },
                label = { Text(tr("加序号")) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = c.signalWash,
                ),
            )
            FilterChip(
                selected = !numberedMode,
                onClick = { numberedMode = false },
                label = { Text(tr("查找替换")) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = c.signalWash,
                ),
            )
        }
        if (numberedMode) {
            OutlinedTextField(
                value = prefix,
                onValueChange = { prefix = it },
                singleLine = true,
                label = { Text(tr("前缀")) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it.filter { ch -> ch.isDigit() }.take(6) },
                    singleLine = true,
                    label = { Text(tr("起始序号")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = digitsText,
                    onValueChange = { digitsText = it.filter { ch -> ch.isDigit() }.take(1) },
                    singleLine = true,
                    label = { Text(tr("位数")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { keepExtension = !keepExtension },
            ) {
                Checkbox(checked = keepExtension, onCheckedChange = { keepExtension = it })
                Text(tr("保留原扩展名"), style = MaterialTheme.typography.bodyMedium, color = c.ink)
            }
        } else {
            OutlinedTextField(
                value = findText,
                onValueChange = { findText = it },
                singleLine = true,
                label = { Text(tr("查找")) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = replaceText,
                onValueChange = { replaceText = it },
                singleLine = true,
                label = { Text(tr("替换为（可留空）")) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            text = tr("预览"),
            style = MaterialTheme.typography.labelMedium,
            color = c.muted,
        )
        plan.previews.take(4).forEach { preview ->
            Text(
                text = if (preview.changed) {
                    "${preview.entry.name} → ${preview.newName}"
                } else {
                    trF("%1\$s（不变）", preview.entry.name)
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (plan.previews.size > 4) {
            Text(
                text = trF("… 还有 %1\$s 项", plan.previews.size - 4),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
        if (plan.error != null) {
            Text(plan.error, style = MaterialTheme.typography.bodySmall, color = c.danger)
        } else if (!numberedMode && findText.isEmpty()) {
            Text(
                text = tr("输入要查找的文字"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}

private sealed interface PropertiesState {
    data object Computing : PropertiesState
    data class Sums(val sums: FileInspect.Checksums) : PropertiesState
    data class Folder(val count: Int, val bytes: Long) : PropertiesState
    data class Failed(val message: String) : PropertiesState
}

/** 属性页：名称/位置/类型/大小/修改时间；文件算 MD5 / SHA-1 / SHA-256 并可粘贴校验值对比，文件夹统计条目数与总大小。 */
@Composable
internal fun PropertiesDialog(entry: Entry, viewModel: BrowserViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = Arke.colors
    var state by remember(entry.node.key) { mutableStateOf<PropertiesState>(PropertiesState.Computing) }
    var progressBytes by remember(entry.node.key) { mutableStateOf(0L) }
    var progressCount by remember(entry.node.key) { mutableStateOf(0L) }
    var checkInput by remember(entry.node.key) { mutableStateOf("") }
    LaunchedEffect(entry.node.key) {
        state = PropertiesState.Computing
        if (entry.isDirectory) {
            try {
                val (count, bytes) = viewModel.computeDirectorySummary(entry) { seen -> progressCount = seen }
                state = PropertiesState.Folder(count, bytes)
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (t: Throwable) {
                state = PropertiesState.Failed(t.message ?: tr("无法统计"))
            }
        } else {
            try {
                val sums = viewModel.computeChecksums(entry) { done -> progressBytes = done }
                state = PropertiesState.Sums(sums)
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (t: Throwable) {
                state = PropertiesState.Failed(t.message ?: tr("无法计算"))
            }
        }
    }
    ArkeDialog(
        onDismissRequest = onDismiss,
        title = tr("属性"),
        buttons = {
            ArkePrimaryButton(text = tr("关闭"), onClick = onDismiss)
        },
    ) {
        PropertyText(tr("名称"), entry.name)
        PropertyText(tr("位置"), viewModel.describeLocation(entry))
        PropertyText(tr("类型"), propertyTypeLabel(entry))
        if (entry.isDirectory) {
            entry.modifiedAt?.let { PropertyText(tr("修改时间"), formatFullTime(it)) }
            when (val s = state) {
                is PropertiesState.Computing -> {
                    LinearProgressIndicator(
                        color = c.signal,
                        trackColor = c.wash,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = trF("正在统计内容… 已扫描 %1\$s 项", progressCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                    )
                }

                is PropertiesState.Folder -> {
                    PropertyText(tr("包含"), trF("%1\$s 项", s.count))
                    PropertyText(tr("合计大小"), Formatter.formatShortFileSize(context, s.bytes))
                }

                is PropertiesState.Failed -> Text(
                    text = trF("统计失败：%1\$s", s.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger,
                )

                is PropertiesState.Sums -> Unit
            }
        } else {
            entry.sizeBytes?.let { PropertyText(tr("大小"), Formatter.formatShortFileSize(context, it)) }
            entry.modifiedAt?.let { PropertyText(tr("修改时间"), formatFullTime(it)) }
            when (val s = state) {
                is PropertiesState.Computing -> {
                    PropertyTextLabel(tr("校验和"))
                    val total = entry.sizeBytes ?: 0L
                    if (total > 0) {
                        LinearProgressIndicator(
                            progress = { (progressBytes.toFloat() / total).coerceIn(0f, 1f) },
                            color = c.signal,
                            trackColor = c.wash,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = trF("正在计算 %1\$s%%", (progressBytes * 100 / total).coerceIn(0, 100)),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                        )
                    } else {
                        LinearProgressIndicator(
                            color = c.signal,
                            trackColor = c.wash,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = tr("正在计算…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                        )
                    }
                }

                is PropertiesState.Sums -> {
                    PropertyHash("MD5", s.sums.md5)
                    PropertyHash("SHA-1", s.sums.sha1)
                    PropertyHash("SHA-256", s.sums.sha256)
                    HorizontalDivider(color = c.line)
                    PropertyTextLabel(tr("校验和对比"))
                    OutlinedTextField(
                        value = checkInput,
                        onValueChange = { checkInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        placeholder = {
                            Text(
                                text = tr("粘贴 MD5 / SHA-1 / SHA-256"),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val verdict = ChecksumMatch.compare(checkInput, s.sums)
                    when {
                        verdict == null && checkInput.isNotBlank() -> Text(
                            text = tr("请输入 32、40 或 64 位十六进制校验和"),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                        )

                        verdict != null -> Text(
                            text = if (verdict.matches) {
                                trF("与 %1\$s 一致", verdict.algorithm)
                            } else {
                                trF("与 %1\$s 不一致", verdict.algorithm)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (verdict.matches) c.signal else c.danger,
                        )
                    }
                }

                is PropertiesState.Failed -> Text(
                    text = trF("校验和计算失败：%1\$s", s.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger,
                )

                is PropertiesState.Folder -> Unit
            }
        }
    }
}

@Composable
private fun PropertyHash(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PropertyTextLabel(label)
        SelectionContainer {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = Arke.colors.ink,
            )
        }
    }
}

@Composable
private fun PropertyTextLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Arke.colors.muted,
    )
}

@Composable
private fun PropertyText(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PropertyTextLabel(label)
        SelectionContainer {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Arke.colors.ink)
        }
    }
}

private fun propertyTypeLabel(entry: Entry): String {
    if (entry.isDirectory) return tr("文件夹")
    val ext = extensionOf(entry.name)
    return if (ext.isEmpty()) tr("文件") else trF("%1\$s 文件", ext.uppercase())
}

private fun formatFullTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(millis))
