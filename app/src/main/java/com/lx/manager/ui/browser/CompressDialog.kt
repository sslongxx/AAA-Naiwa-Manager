package com.lx.manager.ui.browser

import com.lx.manager.core.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.lx.manager.core.files.ArchiveCompressRequest
import com.lx.manager.core.files.CompressFormat
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeDialog
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeTextButton
import com.lx.manager.core.i18n.trF

private val SPLIT_OPTIONS: List<Pair<Long, String>> = listOf(
    0L to tr("不分卷"),
    10L * 1024 * 1024 to "10 MB",
    50L * 1024 * 1024 to "50 MB",
    100L * 1024 * 1024 to "100 MB",
    500L * 1024 * 1024 to "500 MB",
)

/** 压缩对话框：格式、文件名、ZIP 密码、ZIP/7Z 分卷；非本机位置只允许普通 ZIP。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompressDialog(
    defaultBaseName: String,
    itemCount: Int,
    canAdvanced: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ArchiveCompressRequest) -> Unit,
) {
    val c = Arke.colors
    var format by remember { mutableStateOf(CompressFormat.ZIP) }
    var baseName by remember { mutableStateOf(defaultBaseName) }
    var password by remember { mutableStateOf("") }
    var splitBytes by remember { mutableStateOf(0L) }
    val formats = if (canAdvanced) CompressFormat.entries else listOf(CompressFormat.ZIP)
    val fullName = (baseName.trim().ifBlank { tr("压缩包") }) + format.extension

    ArkeDialog(
        onDismissRequest = onDismiss,
        title = tr("压缩"),
        subtitle = if (itemCount > 0) trF("已选 %1\$s 项", itemCount) else null,
        buttons = {
            ArkeTextButton(text = tr("取消"), onClick = onDismiss)
            ArkePrimaryButton(
                text = tr("开始压缩"),
                enabled = baseName.isNotBlank(),
                onClick = {
                    onConfirm(
                        ArchiveCompressRequest(
                            format = format,
                            baseName = baseName.trim(),
                            password = if (format.supportsPassword) password else "",
                            splitBytes = if (format.supportsSplit) splitBytes else 0L,
                        ),
                    )
                },
            )
        },
    ) {
        OutlinedTextField(
            value = baseName,
            onValueChange = { baseName = it },
            singleLine = true,
            label = { Text(tr("压缩包名称")) },
            supportingText = {
                Text(trF("将生成：%1\$s", fullName) + if (splitBytes > 0 && format.supportsSplit) tr("（分卷：.001、.002…）") else "")
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Text(tr("格式"), style = MaterialTheme.typography.labelLarge, color = c.muted)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            formats.forEach { option ->
                FilterChip(
                    selected = format == option,
                    onClick = {
                        format = option
                        if (!option.supportsPassword) password = ""
                        if (!option.supportsSplit) splitBytes = 0L
                    },
                    label = { Text(tr(option.label)) },
                )
            }
        }
        if (canAdvanced) {
            if (format.supportsPassword) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text(tr("密码（可选）")) },
                    visualTransformation = PasswordVisualTransformation(),
                    supportingText = { Text(tr("ZIP 使用 AES-256 加密；留空则不加密")) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (format.supportsSplit) {
                Text(tr("分卷大小"), style = MaterialTheme.typography.labelLarge, color = c.muted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SPLIT_OPTIONS.forEach { (bytes, label) ->
                        FilterChip(
                            selected = splitBytes == bytes,
                            onClick = { splitBytes = bytes },
                            label = { Text(label) },
                        )
                    }
                }
                Text(
                    text = tr("分卷会切成 .001、.002… 多个文件；打开 .001 即可浏览或解压（仅 ZIP / 7Z）。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            } else if (format != CompressFormat.ZIP) {
                Text(
                    text = tr("当前格式不加密；密码加密仅支持 ZIP（AES-256）。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
        } else {
            Text(
                text = tr("当前选择包含 SAF / 网络位置，或目标不是本机文件夹：仅支持普通 ZIP（不支持密码与分卷）。"),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}
