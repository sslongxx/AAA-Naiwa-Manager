package com.lx.manager.ui.preview

import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lx.manager.R
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.files.ArchiveChild
import com.lx.manager.ui.icons.ArkeNameIcon
import com.lx.manager.ui.theme.Arke

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ArchiveChildRow(
    child: ArchiveChild,
    editable: Boolean,
    menuExpanded: Boolean,
    onClick: () -> Unit,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val c = Arke.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) c.signalWash else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_arke_check),
                    contentDescription = null,
                    tint = c.signal,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Spacer(Modifier.size(18.dp))
            }
            Spacer(Modifier.width(6.dp))
        }
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            ArkeNameIcon(
                name = child.name,
                isDirectory = child.isDir,
                size = 30.dp,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = child.name,
            style = MaterialTheme.typography.bodyLarge,
            color = c.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!child.isDir) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = Formatter.formatShortFileSize(context, child.size),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
        if (!selectionMode && (editable || !child.isDir)) {
            Box {
                IconButton(onClick = onMenuOpen, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arke_more),
                        contentDescription = tr("更多操作"),
                        tint = c.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = onMenuDismiss) {
                    DropdownMenuItem(
                        text = { Text(tr("用其他应用打开")) },
                        onClick = {
                            onMenuDismiss()
                            onOpenExternal()
                        },
                    )
                    if (editable) {
                        DropdownMenuItem(text = { Text(tr("重命名")) }, onClick = onRename)
                        DropdownMenuItem(text = { Text(tr("删除")) }, onClick = onDelete)
                    }
                }
            }
        }
    }
}
