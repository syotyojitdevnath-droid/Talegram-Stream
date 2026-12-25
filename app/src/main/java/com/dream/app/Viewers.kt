package com.dream.app

import android.content.pm.ActivityInfo
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun VideoPager(feed: Feed, start: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pal = LocalPalette.current
    val items = feed.items
    var index by remember { mutableIntStateOf(start.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    val player = remember { ExoPlayer.Builder(ctx).build() }
    val indexNow = rememberUpdatedState(index)
    var speed by remember { mutableFloatStateOf(1f) }
    var ratio by remember { mutableFloatStateOf(16f / 9f) }
    var playing by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var show by remember { mutableStateOf(true) }
    var playError by remember { mutableStateOf("") }
    var dragY by remember { mutableFloatStateOf(0f) }
    var note by remember { mutableStateOf("") }
    var lastTap by remember { mutableLongStateOf(0L) }

    BackHandler { onClose() }

    fun go(dir: Int) {
        val target = index + dir
        if (target in items.indices) index = target
        else if (dir > 0) scope.launch {
            feed.more()
            if (index < items.lastIndex) index += 1
        }
    }

    DisposableEffect(player) {
        view.keepScreenOn = true
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(v: VideoSize) {
                if (v.height > 0) ratio = v.width * v.pixelWidthHeightRatio / v.height
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(error: PlaybackException) {
                playError = "This video is unavailable"
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    val i = indexNow.value
                    if (i < items.lastIndex) index = i + 1
                }
            }
        }
        player.addListener(listener)
        onDispose {
            view.keepScreenOn = false
            player.removeListener(listener)
            player.release()
        }
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) player.pause() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(index, items.size) {
        if (index >= items.size - 3) feed.more()
    }

    LaunchedEffect(index) {
        val m = items.getOrNull(index) ?: return@LaunchedEffect
        playError = ""
        val source = ProgressiveMediaSource.Factory(DataSource.Factory { TdDataSource(m.fileId, m.fileSize) })
            .createMediaSource(MediaItem.fromUri("td://${m.fileId}"))
        player.setMediaSource(source)
        player.prepare()
        val saved = Store.pos(m.uniqueId)
        if (saved > 3000) player.seekTo(saved)
        player.setPlaybackSpeed(speed)
        player.playWhenReady = true
        items.getOrNull(index + 1)?.let { if (it.isVideo) Td.prefetch(it.fileId) }
        try {
            awaitCancellation()
        } finally {
            runCatching { Store.setPos(m.uniqueId, player.currentPosition) }
            val busy = Downloads.jobs.any { it.fileId == m.fileId && it.status in setOf("queued", "running") }
            if (!busy) Td.drop(m.fileId)
        }
    }

    LaunchedEffect(player) {
        while (true) {
            runCatching {
                pos = player.currentPosition
                dur = player.duration.coerceAtLeast(0)
            }
            delay(400)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c -> TextureView(c) },
            update = { player.setVideoTextureView(it) },
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(ratio.coerceIn(0.4f, 2.4f))
                .graphicsLayer { translationY = dragY * 0.25f }
        )
        Box(
            Modifier.fillMaxSize().pointerInput(index) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var last = down.position
                    var totalX = 0f
                    var totalY = 0f
                    var mode = 0
                    val slop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - last.x
                        val dy = change.position.y - last.y
                        last = change.position
                        totalX += dx
                        totalY += dy
                        if (mode == 0 && (abs(totalX) > slop || abs(totalY) > slop)) {
                            mode = if (abs(totalY) > abs(totalX)) 1 else 2
                        }
                        if (mode == 2 && player.duration > 0) {
                            val delta = (dx / size.width.coerceAtLeast(1) * player.duration).toLong()
                            player.seekTo((player.currentPosition + delta).coerceIn(0L, player.duration))
                            change.consume()
                        } else if (mode == 1) {
                            dragY = totalY
                            change.consume()
                        }
                    }
                    if (mode == 1) {
                        when {
                            totalY < -90f -> go(1)
                            totalY > 90f -> go(-1)
                        }
                        dragY = 0f
                    } else if (mode == 0 && hypot((last.x - startPos.x).toDouble(), (last.y - startPos.y).toDouble()) < slop) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastTap < 280) {
                            lastTap = 0L
                            val d = if (startPos.x < size.width / 2) -10_000L else 10_000L
                            player.seekTo((player.currentPosition + d).coerceAtLeast(0L))
                        } else {
                            lastTap = now
                            show = !show
                        }
                    } else dragY = 0f
                }
            }
        )
        if (playError.isNotEmpty()) {
            Text(playError, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
        }
        if (show) {
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().background(Color(0x66000000)).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
                Text(
                    "${index + 1}/${items.size.coerceAtLeast(1)}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    speed = when (speed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
                    player.setPlaybackSpeed(speed)
                }) { Text("${speed}x", color = pal.primary) }
                IconButton(onClick = {
                    val act = ctx as? android.app.Activity ?: return@IconButton
                    act.requestedOrientation = when (act.requestedOrientation) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }) { Icon(Icons.Filled.ScreenRotation, "Rotate", tint = Color.White) }
                IconButton(onClick = {
                    items.getOrNull(index)?.let {
                        Downloads.enqueue(it, it.caption.ifBlank { "Talegram ${it.msgId}" })
                        note = "Download started"
                    }
                }) { Icon(Icons.Filled.Download, "Download", tint = Color.White) }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0x99000000)).padding(12.dp)
            ) {
                val cap = items.getOrNull(index)?.caption.orEmpty()
                if (cap.isNotEmpty()) Text(cap, color = Color.White, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                if (note.isNotEmpty()) Text(note, color = pal.primary, style = MaterialTheme.typography.labelSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (playing) player.pause() else player.play() }) {
                        Text(if (playing) "❚❚" else "▶", color = Color.White)
                    }
                    Slider(
                        value = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f,
                        onValueChange = { pos = (it * dur).toLong(); player.seekTo(pos) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        fmtDur((pos / 1000).toInt()) + " / " + fmtDur((dur / 1000).toInt()),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoPager(feed: Feed, start: Int, onClose: () -> Unit) {
    val items = feed.items
    val pager = rememberPagerState(start.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size.coerceAtLeast(1) }
    var zoomed by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val pal = LocalPalette.current
    BackHandler { onClose() }
    LaunchedEffect(pager.currentPage, items.size) {
        if (pager.currentPage >= items.size - 3) feed.more()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { i ->
            val m = items.getOrNull(i)
            if (m == null) Box(Modifier.fillMaxSize())
            else ZoomPhoto(m) { zoomed = it }
        }
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
            Text("${pager.currentPage + 1}/${items.size}", color = Color.White, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                items.getOrNull(pager.currentPage)?.let {
                    Downloads.enqueue(it, it.caption.ifBlank { "Talegram ${it.msgId}" })
                    note = "Download started"
                }
            }) { Icon(Icons.Filled.Download, "Download", tint = Color.White) }
        }
        if (note.isNotEmpty()) {
            Text(note, color = pal.primary, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}

@Composable
fun ZoomPhoto(m: Media, onZoom: (Boolean) -> Unit) {
    val bmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, m.fileId) {
        value = Thumbs.load(m.fileId, 1600, useCache = false)
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        val fingers = ev.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            scale = (scale * ev.calculateZoom()).coerceIn(1f, 5f)
                            off = if (scale > 1f) off + ev.calculatePan() else Offset.Zero
                            onZoom(scale > 1f)
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; off = Offset.Zero } else scale = 2.5f
                    onZoom(scale > 1f)
                })
            },
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                b.asImageBitmap(), null,
                Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = off.x, translationY = off.y),
                contentScale = ContentScale.Fit
            )
        } else {
            Thumb(m.thumbFileId, m.mini, Modifier.fillMaxSize(), scale = ContentScale.Fit)
        }
    }
}
