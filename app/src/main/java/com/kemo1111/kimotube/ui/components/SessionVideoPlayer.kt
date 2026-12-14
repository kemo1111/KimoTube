package com.kemo1111.kimotube.ui.components

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.kemo1111.kimotube.R
import com.kemo1111.kimotube.data.PlaybackOption
import com.kemo1111.kimotube.playback.PlaybackService
import com.kemo1111.kimotube.ui.findActivity
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private const val SEEK_STEP_MS = 10_000L
private const val CONTROLS_TIMEOUT_MS = 3_500L

/** Connects to the playback service; playback survives this composable leaving the screen. */
@Composable
fun rememberPlaybackController(): MediaController? {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { controller = runCatching { future.get() }.getOrNull() },
            ContextCompat.getMainExecutor(context)
        )
        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }

    return controller
}

@Composable
fun SessionVideoPlayer(
    option: PlaybackOption,
    title: String,
    startPositionMs: Long,
    modifier: Modifier = Modifier,
    zoomable: Boolean = false,
    fillScreen: Boolean = false,
    fullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onEnterPip: () -> Unit = {},
) {
    val context = LocalContext.current
    val controller = rememberPlaybackController()
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(true) }
    var playPulse by remember { mutableIntStateOf(0) }
    var gestureLabel by remember { mutableStateOf<String?>(null) }
    var gestureFraction by remember { mutableFloatStateOf(0f) }
    var seekRipple by remember { mutableStateOf<SeekRipple?>(null) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(controller, option.id) {
        val current = controller ?: return@LaunchedEffect
        val args = Bundle().apply {
            putString(PlaybackService.ARG_KIND, option.kind.name)
            putString(PlaybackService.ARG_VIDEO_URL, option.videoUrl.orEmpty())
            putString(PlaybackService.ARG_AUDIO_URL, option.audioUrl.orEmpty())
            putString(PlaybackService.ARG_TITLE, title)
            putLong(PlaybackService.ARG_POSITION_MS, startPositionMs)
        }
        current.sendCustomCommand(
            SessionCommand(PlaybackService.COMMAND_SET_SOURCE, Bundle.EMPTY),
            args
        )
    }

    LaunchedEffect(controller, scrubbing) {
        while (true) {
            controller?.let { player ->
                playing = player.isPlaying
                durationMs = player.duration.coerceAtLeast(0L)
                if (!scrubbing) positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            delay(400)
        }
    }

    LaunchedEffect(controlsVisible, interactionTick) {
        if (controlsVisible) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureLabel) {
        if (gestureLabel != null) {
            delay(800)
            gestureLabel = null
        }
    }

    LaunchedEffect(seekRipple) {
        if (seekRipple != null) {
            delay(650)
            seekRipple = null
        }
    }

    fun nudgeControls() {
        controlsVisible = true
        interactionTick++
    }

    fun seekBy(deltaMs: Long) {
        val player = controller ?: return
        val target = (player.currentPosition + deltaMs).coerceAtLeast(0L)
        player.seekTo(target)
        positionMs = target
        nudgeControls()
    }

    fun togglePlayPause() {
        val player = controller ?: return
        player.playWhenReady = !player.isPlaying
        playing = player.playWhenReady
        playPulse++
        nudgeControls()
    }

    fun changeVolume(up: Boolean) {
        val manager = audioManager ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (if (up) current + 1 else current - 1).coerceIn(0, max)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        gestureFraction = if (max == 0) 0f else next.toFloat() / max
        gestureLabel = "Volume " + (gestureFraction * 100).roundToInt() + "%"
    }

    fun changeBrightness(up: Boolean) {
        val window = activity?.window ?: return
        val attributes = window.attributes
        val current = if (attributes.screenBrightness < 0f) 0.5f else attributes.screenBrightness
        val next = (current + if (up) 0.08f else -0.08f).coerceIn(0.05f, 1f)
        attributes.screenBrightness = next
        window.attributes = attributes
        gestureFraction = next
        gestureLabel = "Brightness " + (next * 100).roundToInt() + "%"
    }

    val zoomModifier = if (zoomable) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(1f, 3f)
                offset = if (scale > 1f) offset + pan else Offset.Zero
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { nudgeControls() },
                    onDoubleTap = { tap ->
                        val width = size.width.toFloat()
                        when {
                            tap.x < width / 3f -> {
                                seekBy(-SEEK_STEP_MS)
                                seekRipple = SeekRipple(0.2f, -10)
                            }
                            tap.x > width * 2f / 3f -> {
                                seekBy(SEEK_STEP_MS)
                                seekRipple = SeekRipple(0.8f, 10)
                            }
                            else -> togglePlayPause()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                var startX = 0f
                var dragTotal = 0f
                detectVerticalDragGestures(
                    onDragStart = { start -> startX = start.x },
                    onDragEnd = { dragTotal = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragTotal += dragAmount
                        val threshold = size.height * 0.05f
                        if (dragTotal <= -threshold) {
                            if (startX < size.width / 2f) changeBrightness(true) else changeVolume(true)
                            dragTotal = 0f
                        } else if (dragTotal >= threshold) {
                            if (startX < size.width / 2f) changeBrightness(false) else changeVolume(false)
                            dragTotal = 0f
                        }
                    }
                )
            }
            .then(zoomModifier)
    ) {
        if (controller == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Starting player...",
                    style = MaterialTheme.typography.bodySmall,
                    color = YtTextSecondary
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        resizeMode = if (fillScreen) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }
                },
                update = { view -> view.player = controller },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }

        if (option.isAudioOnly) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF101010))
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Audio only",
                    style = MaterialTheme.typography.titleLarge,
                    color = YtTextPrimary
                )
                Text(
                    text = option.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = YtTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        // double-tap seek ripple
        seekRipple?.let { ripple ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = if (ripple.xFraction < 0.5f) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0x66000000), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fullscreen),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer { rotationZ = if (ripple.seconds > 0) 0f else 180f }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${if (ripple.seconds > 0) "+" else "-"}${kotlin.math.abs(ripple.seconds)} seconds",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        // play / pause pulse
        AnimatedVisibility(
            visible = playPulse > 0 && !playing,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(350)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(Color(0x66000000), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // volume / brightness indicator
        AnimatedVisibility(
            visible = gestureLabel != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(400)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = gestureLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(4.dp)
                        .background(Color(0x55FFFFFF), RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(gestureFraction.coerceIn(0f, 1f))
                            .height(4.dp)
                            .background(YtRed, RoundedCornerShape(2.dp))
                    )
                }
            }
        }

        // controls overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(400)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
            ) {
                IconButton(
                    onClick = { togglePlayPause() },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .background(Color(0x66000000), CircleShape)
                ) {
                    if (playing) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pause),
                            contentDescription = "Pause",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onEnterPip() },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(0x99000000), CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pip),
                            contentDescription = "Picture in picture",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = { onToggleFullscreen() },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(0x99000000), CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(
                                if (fullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen
                            ),
                            contentDescription = if (fullscreen) "Exit fullscreen" else "Fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatTime(if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Slider(
                            value = if (scrubbing) scrubFraction else {
                                if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                            },
                            onValueChange = { value ->
                                scrubbing = true
                                scrubFraction = value
                                nudgeControls()
                            },
                            onValueChangeFinished = {
                                val target = (scrubFraction * durationMs).toLong()
                                controller?.seekTo(target)
                                positionMs = target
                                scrubbing = false
                                nudgeControls()
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = YtRed,
                                activeTrackColor = YtRed,
                                inactiveTrackColor = Color(0x66FFFFFF)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatTime(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                    if (scrubbing) {
                        Text(
                            text = "Seek to " + formatTime((scrubFraction * durationMs).toLong()),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class SeekRipple(val xFraction: Float, val seconds: Int)

private fun formatTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
