package com.lx.manager.ui.preview

import com.lx.manager.core.i18n.tr

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.StorageNode
import com.lx.manager.core.storage.contentUri
import com.lx.manager.ui.theme.Arke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.lx.manager.core.i18n.trF

/**
 * 解析媒体地址：本机 / SAF 立刻完成，网络位置要先取缓存副本，所以放到 IO 线程。
 * 返回 (是否解析完成, content:// 地址)。
 */
@Composable
private fun rememberNodeUri(node: StorageNode, context: Context): Pair<Boolean, Uri?> {
    var ready by remember(node.key) { mutableStateOf(false) }
    var uri by remember(node.key) { mutableStateOf<Uri?>(null) }
    LaunchedEffect(node.key) {
        uri = withContext(Dispatchers.IO) { runCatching { node.contentUri(context) }.getOrNull() }
        ready = true
    }
    return ready to uri
}

// ───────────────────────── 视频 ─────────────────────────

/** 让 TextureView 按视频宽高比居中显示（黑边填充），避免拉伸变形。 */
private fun fitTexture(view: TextureView, videoWidth: Int, videoHeight: Int) {
    if (videoWidth <= 0 || videoHeight <= 0 || view.width == 0 || view.height == 0) return
    val viewW = view.width.toFloat()
    val viewH = view.height.toFloat()
    val scale = minOf(viewW / videoWidth, viewH / videoHeight)
    val matrix = Matrix()
    matrix.setScale(
        videoWidth * scale / viewW,
        videoHeight * scale / viewH,
        viewW / 2f,
        viewH / 2f,
    )
    view.setTransform(matrix)
}

@Composable
internal fun VideoPreview(entry: Entry) {
    val context = LocalContext.current
    val (ready, uri) = rememberNodeUri(entry.node, context)
    var error by remember(entry.node.key) { mutableStateOf<String?>(null) }
    var prepared by remember(uri) { mutableStateOf(false) }
    var playing by remember(uri) { mutableStateOf(false) }
    var duration by remember(uri) { mutableStateOf(0) }
    var position by remember(uri) { mutableStateOf(0) }
    var scrubbing by remember(uri) { mutableStateOf(false) }
    var scrubFraction by remember(uri) { mutableStateOf(0f) }
    // Array 作为可变格子，方便 TextureView 回调与 Compose 共享同一个 MediaPlayer。
    val player = remember(uri) { arrayOfNulls<MediaPlayer>(1) }
    val c = Arke.colors

    if (!ready) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.signal)
        }
        return
    }
    if (uri == null) {
        MessageState(tr("无法生成视频地址（仅支持本机文件、已授权的 SAF 文档与网络位置）"))
        return
    }

    DisposableEffect(uri) {
        onDispose {
            player[0]?.let { runCatching { it.release() } }
            player[0] = null
        }
    }

    LaunchedEffect(prepared, playing, scrubbing) {
        while (prepared && playing && !scrubbing && error == null) {
            runCatching { player[0]?.let { position = it.currentPosition } }
            delay(400)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        key(uri) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                surface: SurfaceTexture,
                                width: Int,
                                height: Int,
                            ) {
                                if (player[0] != null) return
                                runCatching {
                                    val mp = MediaPlayer()
                                    player[0] = mp
                                    mp.setAudioAttributes(
                                        AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_MEDIA)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                            .build(),
                                    )
                                    mp.setDataSource(ctx, uri)
                                    mp.setSurface(Surface(surface))
                                    mp.setOnPreparedListener { p ->
                                        prepared = true
                                        duration = p.duration.coerceAtLeast(0)
                                        fitTexture(this@apply, p.videoWidth, p.videoHeight)
                                        p.start()
                                        playing = true
                                    }
                                    mp.setOnVideoSizeChangedListener { p, vw, vh ->
                                        fitTexture(this@apply, vw, vh)
                                    }
                                    mp.setOnCompletionListener {
                                        playing = false
                                        position = duration
                                    }
                                    mp.setOnErrorListener { _, what, extra ->
                                        error = trF("视频播放失败（%1\$s/%2\$s）", what, extra)
                                        playing = false
                                        true
                                    }
                                    mp.prepareAsync()
                                }.onFailure {
                                    error = trF("视频播放失败：%1\$s", it.message ?: it.javaClass.simpleName)
                                    playing = false
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surface: SurfaceTexture,
                                width: Int,
                                height: Int,
                            ) {
                                player[0]?.let { fitTexture(this@apply, it.videoWidth, it.videoHeight) }
                            }

                            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                player[0]?.let { runCatching { it.release() } }
                                player[0] = null
                                prepared = false
                                playing = false
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                        }
                    }
                },
                onRelease = { view -> view.surfaceTextureListener = null },
            )
        }

        when {
            error != null -> Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color(0xCC1C1917),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = error.orEmpty(),
                    color = Color(0xFFF5F5F4),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }

            prepared -> Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                PlaybackSlider(
                    duration = duration,
                    position = position,
                    scrubbing = scrubbing,
                    scrubFraction = scrubFraction,
                    enabled = prepared && duration > 0,
                    onScrub = { value ->
                        if (duration > 0) {
                            scrubbing = true
                            scrubFraction = value
                            position = (value * duration).toInt()
                        }
                    },
                    onScrubFinished = {
                        if (scrubbing && duration > 0) {
                            val target = (scrubFraction * duration).toInt().coerceIn(0, duration)
                            runCatching { player[0]?.seekTo(target) }
                            position = target
                        }
                        scrubbing = false
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(position),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF5F5F4),
                    )
                    IconButton(
                        onClick = {
                            val mp = player[0] ?: return@IconButton
                            if (playing) {
                                runCatching { mp.pause() }
                                playing = false
                            } else {
                                runCatching {
                                    if (duration > 0 && position >= duration) {
                                        mp.seekTo(0)
                                        position = 0
                                    }
                                    mp.start()
                                }
                                playing = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) tr("暂停") else tr("播放"),
                            tint = Color(0xFFF5F5F4),
                        )
                    }
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF5F5F4),
                    )
                }
            }
        }
    }
}

// ───────────────────────── 音频 ─────────────────────────

@Composable
internal fun AudioPreview(entry: Entry, onSubtitle: (String) -> Unit) {
    val context = LocalContext.current
    val (ready, uri) = rememberNodeUri(entry.node, context)

    if (!ready) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Arke.colors.signal)
        }
        return
    }
    if (uri == null) {
        MessageState(tr("无法生成音频地址（仅支持本机文件、已授权的 SAF 文档与网络位置）"))
        return
    }

    var prepared by remember(uri) { mutableStateOf(false) }
    var playing by remember(uri) { mutableStateOf(false) }
    var duration by remember(uri) { mutableStateOf(0) }
    var position by remember(uri) { mutableStateOf(0) }
    var scrubbing by remember(uri) { mutableStateOf(false) }
    var scrubFraction by remember(uri) { mutableStateOf(0f) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    val c = Arke.colors

    val player = remember(uri) {
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            setDataSource(context, uri)
            setOnPreparedListener { mp ->
                prepared = true
                duration = mp.duration.coerceAtLeast(0)
                mp.start()
                playing = true
                onSubtitle(tr("正在播放"))
            }
            setOnCompletionListener {
                playing = false
                position = duration
                onSubtitle(tr("播放完毕"))
            }
            setOnErrorListener { _, what, extra ->
                error = trF("音频播放失败（%1\$s/%2\$s）", what, extra)
                playing = false
                true
            }
            prepareAsync()
        }
    }

    DisposableEffect(uri) {
        onDispose { runCatching { player.release() } }
    }

    LaunchedEffect(prepared, playing, scrubbing) {
        while (prepared && playing && !scrubbing && error == null) {
            runCatching { position = player.currentPosition }
            delay(400)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Surface(
            shape = CircleShape,
            color = c.signalWash,
            modifier = Modifier.size(120.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = c.signal,
                    modifier = Modifier.size(56.dp),
                )
            }
        }
        Text(
            text = entry.name,
            style = MaterialTheme.typography.titleMedium,
            color = c.ink,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))

        if (error != null) {
            Text(
                text = error.orEmpty(),
                color = c.danger,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        } else {
            PlaybackSlider(
                duration = duration,
                position = position,
                scrubbing = scrubbing,
                scrubFraction = scrubFraction,
                enabled = prepared && duration > 0,
                onScrub = { value ->
                    if (duration > 0) {
                        scrubbing = true
                        scrubFraction = value
                        position = (value * duration).toInt()
                    }
                },
                onScrubFinished = {
                    if (scrubbing && duration > 0) {
                        val target = (scrubFraction * duration).toInt().coerceIn(0, duration)
                        runCatching { player.seekTo(target) }
                        position = target
                    }
                    scrubbing = false
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatDuration(position), style = MaterialTheme.typography.labelSmall, color = c.muted)
                Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
            FilledIconButton(
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = c.signal,
                    contentColor = c.onSignal,
                ),
                onClick = {
                    if (!prepared) return@FilledIconButton
                    if (playing) {
                        runCatching { player.pause() }
                        playing = false
                        onSubtitle(tr("已暂停"))
                    } else {
                        runCatching {
                            if (duration > 0 && position >= duration) {
                                player.seekTo(0)
                                position = 0
                            }
                            player.start()
                        }
                        playing = true
                        onSubtitle(tr("正在播放"))
                    }
                },
                modifier = Modifier.size(64.dp),
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playing) tr("暂停") else tr("播放"),
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = if (prepared) tr("拖动进度条可以跳转，点按钮暂停或继续") else tr("准备中…"),
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
            )
        }
    }
}

/** 可拖动的播放进度条，音频与视频共用。 */
@Composable
private fun PlaybackSlider(
    duration: Int,
    position: Int,
    scrubbing: Boolean,
    scrubFraction: Float,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val c = Arke.colors
    val value = if (duration > 0) {
        if (scrubbing) scrubFraction.coerceIn(0f, 1f) else (position.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    Slider(
        value = value,
        onValueChange = onScrub,
        onValueChangeFinished = onScrubFinished,
        enabled = enabled && duration > 0,
        modifier = Modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            thumbColor = c.signal,
            activeTrackColor = c.signal,
            inactiveTrackColor = c.wash,
            disabledThumbColor = c.subtle,
            disabledActiveTrackColor = c.subtle,
            disabledInactiveTrackColor = c.wash,
        ),
    )
}

private fun formatDuration(millis: Int): String {
    val totalSeconds = (millis.coerceAtLeast(0)) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
