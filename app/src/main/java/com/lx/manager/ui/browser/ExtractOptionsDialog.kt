package com.lx.manager.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lx.manager.core.i18n.tr
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeDialog
import com.lx.manager.ui.theme.ArkePrimaryButton
import com.lx.manager.ui.theme.ArkeTextButton

/** 多选解压的目标与附加动作。 */
data class ExtractOptions(
    val useCustomFolder: Boolean,
    val folderName: String,
    val useOtherPane: Boolean,
    val moveToTrashAfter: Boolean,
)

/**
 * 解压选项（对齐 MT）：
 *  - 解压到当前目录：在当前目录下为每个压缩包新建同名文件夹；
 *  - 解压到文件夹…：把全部内容解到当前目录下的一个指定文件夹（不再按包分文件夹）；
 *  - 解压到另一窗口路径：目标改为另一栏当前目录（需另一栏在本机存储）；
 *  - 解压后删除源文件：解压成功后把源压缩包移入回收站（可在回收站恢复）。
 */
@Composable
internal fun ExtractOptionsDialog(
    defaultFolderName: String,
    archiveCount: Int,
    hasOtherPane: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ExtractOptions) -> Unit,
) {
    val c = Arke.colors
    var useCustomFolder by remember { mutableStateOf(true) }
    var folderName by remember { mutableStateOf(defaultFolderName) }
    var useOtherPane by remember { mutableStateOf(false) }
    var moveToTrashAfter by remember { mutableStateOf(false) }

    ArkeDialog(
        onDismissRequest = onDismiss,
        title = tr("解压"),
        subtitle = if (archiveCount > 1) tr("已选 %1\$d 个压缩包").format(archiveCount) else null,
        buttons = {
            ArkeTextButton(text = tr("关闭"), onClick = onDismiss)
            ArkePrimaryButton(
                text = tr("确定"),
                enabled = !useCustomFolder || folderName.isNotBlank(),
                onClick = {
                    onConfirm(
                        ExtractOptions(
                            useCustomFolder = useCustomFolder && !useOtherPane,
                            folderName = folderName.trim(),
                            useOtherPane = useOtherPane && hasOtherPane,
                            moveToTrashAfter = moveToTrashAfter,
                        ),
                    )
                },
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.RadioButton) { useCustomFolder = false }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = !useCustomFolder, onClick = { useCustomFolder = false })
            Text(text = tr("解压到当前目录"), style = MaterialTheme.typography.bodyLarge, color = c.ink)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.RadioButton, enabled = !useOtherPane) { useCustomFolder = true }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = useCustomFolder,
                onClick = { useCustomFolder = true },
                enabled = !useOtherPane,
            )
            Text(
                text = tr("解压到文件夹…"),
                style = MaterialTheme.typography.bodyLarge,
                color = if (useOtherPane) c.disabled else c.ink,
            )
        }
        OutlinedTextField(
            value = folderName,
            onValueChange = { folderName = it },
            singleLine = true,
            enabled = useCustomFolder && !useOtherPane,
            label = { Text(tr("目标文件夹名")) },
            supportingText = { Text(tr("全部压缩包的内容将解到当前目录的这个文件夹里")) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (hasOtherPane) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) { useOtherPane = !useOtherPane }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = useOtherPane, onCheckedChange = { useOtherPane = it })
                Column {
                    Text(text = tr("解压到另一窗口路径"), style = MaterialTheme.typography.bodyLarge, color = c.ink)
                    Text(
                        text = tr("目标改为另一栏当前所在的文件夹"),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Checkbox) { moveToTrashAfter = !moveToTrashAfter }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = moveToTrashAfter, onCheckedChange = { moveToTrashAfter = it })
            Column {
                Text(text = tr("解压后删除源文件"), style = MaterialTheme.typography.bodyLarge, color = c.ink)
                Text(
                    text = tr("解压成功后把源压缩包移入回收站（可在回收站恢复）"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
        }
    }
}
