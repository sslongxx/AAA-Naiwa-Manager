package com.lx.manager.ui.settings

import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lx.manager.core.i18n.UiLang
import com.lx.manager.core.i18n.tr
import com.lx.manager.nativebridge.ArkeNative
import com.lx.manager.ui.theme.Arke
import com.lx.manager.ui.theme.ArkeTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 全屏使用指南：从 assets 读取当前语言版本的 Markdown，用内核渲染为只读页面。 */
@Composable
internal fun GuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = Arke.colors
    val english = UiLang.english
    var html by remember(english) { mutableStateOf<String?>(null) }
    LaunchedEffect(english) {
        html = withContext(Dispatchers.IO) {
            runCatching {
                val asset = if (english) "guide/guide_en.md" else "guide/guide_zh.md"
                val bytes = context.assets.open(asset).use { it.readBytes() }
                ArkeNative.previewMarkdown(if (english) "User Guide.md" else "使用指南.md", bytes)
            }.getOrDefault("<html><body><p>Guide unavailable</p></body></html>")
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = c.ground) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("使用指南"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.ink,
                    )
                    ArkeTextButton(text = tr("关闭"), onClick = onDismiss)
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val page = html
                    if (page == null) {
                        CircularProgressIndicator(color = c.signal)
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = false
                                    settings.allowFileAccess = false
                                    settings.domStorageEnabled = false
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    tag = page
                                    loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
                                }
                            },
                            update = { webView ->
                                if (webView.tag != page) {
                                    webView.tag = page
                                    webView.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
