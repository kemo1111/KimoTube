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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.draw.clip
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
import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.kemo1111.kimotube.R
import com.kemo1111.kimotube.data.PlaybackOption
import com.kemo1111.kimotube.data.SubtitleTrack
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

/** How the picture is fitted into the player box, the way a desktop player offers it. */
enum class PlayerAspect(val label: String, val resizeMode: Int, val ratio: Float) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL, 0f),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 0f),
    RATIO_16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FILL, 16f / 9f),
    RATIO_4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FILL, 4f / 3f),
}

/** One selectable audio track, taken from the player's own track list. */
data class AudioTrackChoice(
    val id: String,
    val label: String,
    val selected: Boolean,
    val group: TrackGroup,
    val trackIndex: Int,
)

val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

private enum class PlayerSheet { SUBTITLES, AUDIO, SPEED, ASPECT }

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

/**
 * The player used on the watch screen and in fullscreen.
 *
 * Gestures follow YouTube: double tap a side to seek, double tap the middle to play or pause,
 * drag up or down on a side for brightness or volume. Controls are ours rather than Media3's,
 * which is what lets captions, audio tracks, speed and aspect ratio sit in one row.
 */
@Composable
fun SessionVideoPlayer(
    option: PlaybackOption,
    title: String,
    startPositionMs: Long,
    controller: MediaController?,
    subtitles: List<SubtitleTrack> = emptyList(),
    modifier: Modifier = Modifier,
    zoomable: Boolean = false,
    fillScreen: Boolean = false,
    fullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onEnterPip: () -> Unit = {},
) {
    val context = LocalContext.current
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

    var locked by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var aspect by remember { mutableStateOf(PlayerAspect.FIT) }
    var audioChoices by remember { mutableStateOf<List<AudioTrackChoice>>(emptyList()) }
    var selectedSubtitleId by remember { mutableStateOf<String?>(null) }
    var subtitleNotice by remember { mutableStateOf<String?>(null) }
    var subtitleCheckToken by remember { mutableIntStateOf(0) }

    val sourceKey = PlaybackService.sourceKey(option.kind.name, option.videoUrl, option.audioUrl)

    LaunchedEffect(controller, option.id, subtitles) {
        val player = controller ?: return@LaunchedEffect
        // Coming back from the mini player reconnects to a stream that is already playing.
        if (player.currentMediaItem?.mediaId == sourceKey) return@LaunchedEffect
        val subtitleBundles = ArrayList<Bundle>()
        subtitles.forEach { track ->
            subtitleBundles.add(
                Bundle().apply {
                    putString(PlaybackService.ARG_SUB_ID, track.id)
                    putString(PlaybackService.ARG_SUB_URL, track.url)
                    putString(PlaybackService.ARG_SUB_MIME, track.mimeType)
                    putString(PlaybackService.ARG_SUB_LANGUAGE, track.languageTag)
                    putString(PlaybackService.ARG_SUB_LABEL, track.label)
                }
            )
        }
        val args = Bundle().apply {
            putString(PlaybackService.ARG_KIND, option.kind.name)
            putString(PlaybackService.ARG_VIDEO_URL, option.videoUrl.orEmpty())
            putString(PlaybackService.ARG_AUDIO_URL, option.audioUrl.orEmpty())
            putString(PlaybackService.ARG_TITLE, title)
            putLong(PlaybackService.ARG_POSITION_MS, startPositionMs)
            putParcelableArrayList(PlaybackService.ARG_SUBTITLES, subtitleBundles)
        }
        player.sendCustomCommand(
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
                val tracks = player.currentTracks
                val audio = tracks.groups
                    .filter { it.type == C.TRACK_TYPE_AUDIO }
                    .mapIndexed { index, group ->
                        val format = if (group.length > 0) group.getTrackFormat(group.length - 1) else null
                        val label = format?.label?.takeIf { it.isNotBlank() }
                            ?: format?.language?.takeIf { it.isNotBlank() }
                                ?.let { Locale.forLanguageTag(it).displayLanguage.ifBlank { it } }
                            ?: if (index == 0) "Original audio" else "Audio track " + (index + 1)
                        AudioTrackChoice(
                            id = "audio:" + index,
                            label = label,
                            selected = group.isSelected,
                            group = group.mediaTrackGroup,
                            trackIndex = bestTrackIndex(group),
                        )
                    }
                // TrackGroup instances are not comparable by value, so compare what the user
                // actually sees before replacing the list.
                val signature = audio.map { it.id to it.selected }
                if (signature != audioChoices.map { it.id to it.selected }) audioChoices = audio
            }
            delay(400)
        }
    }

    LaunchedEffect(controlsVisible, interactionTick, sheet, locked) {
        if (controlsVisible && sheet == null && !locked) {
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

    LaunchedEffect(subtitleCheckToken) {
        if (subtitleCheckToken == 0) return@LaunchedEffect
        delay(2_500)
        val player = controller ?: return@LaunchedEffect
        if (selectedSubtitleId == null) return@LaunchedEffect
        val active = player.currentTracks.groups.any {
            it.type == C.TRACK_TYPE_TEXT && it.isSelected
        }
        if (!active) {
            subtitleNotice = "That caption track did not load. The video may not offer it any more."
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

    fun selectSubtitle(id: String?) {
        val player = controller ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (id == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            player.trackSelectionParameters = builder.build()
            selectedSubtitleId = null
            subtitleNotice = null
            return
        }
        val group = player.currentTracks.groups.firstOrNull { candidate ->
            candidate.type == C.TRACK_TYPE_TEXT &&
                candidate.length > 0 &&
                candidate.getTrackFormat(0).id == id
        }
        if (group == null) {
            selectedSubtitleId = id
            subtitleNotice = "That caption track did not load. Try another one."
            return
        }
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
        player.trackSelectionParameters = builder.build()
        selectedSubtitleId = id
        subtitleNotice = null
        subtitleCheckToken++
    }

    fun selectAudio(choice: AudioTrackChoice) {
        val player = controller ?: return
        val applied = runCatching {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setOverrideForType(TrackSelectionOverride(choice.group, choice.trackIndex))
                .build()
        }.isSuccess
        if (!applied) {
            subtitleNotice = null
            gestureLabel = "Could not switch audio track"
        }
    }

    fun changeSpeed(value: Float) {
        controller?.setPlaybackSpeed(value)
        speed = value
    }

    val zoomModifier = if (zoomable) {
        Modifier.pointerInput(locked) {
            if (locked) return@pointerInput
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
            .pointerInput(locked) {
                if (locked) return@pointerInput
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
            .pointerInput(locked) {
                if (locked) return@pointerInput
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
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            keepScreenOn = true
                            setShowSubtitleButton(false)
                            resizeMode = aspect.resizeMode
                            // Captions the way a video app shows them: white text on a soft
                            // black band, so they stay readable over any picture.
                            subtitleView?.setStyle(
                                CaptionStyleCompat(
                                    android.graphics.Color.WHITE,
                                    android.graphics.Color.argb(0xB3, 0, 0, 0),
                                    android.graphics.Color.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_NONE,
                                    android.graphics.Color.WHITE,
                                    null
                                )
                            )
                            subtitleView?.setFixedTextSize(
                                android.util.TypedValue.COMPLEX_UNIT_SP,
                                15f
                            )
                        }
                    },
                    update = { view ->
                        view.player = controller
                        view.resizeMode = aspect.resizeMode
                    },
                    modifier = (if (aspect.ratio > 0f) {
                        Modifier.aspectRatio(aspect.ratio)
                    } else {
                        Modifier.fillMaxSize()
                    }).graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                )
            }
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

        // unlock affordance stays on screen while the controls are locked away
        if (locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .clickable {
                            locked = false
                            nudgeControls()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock the controls",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // controls overlay
        AnimatedVisibility(
            visible = controlsVisible && !locked,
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

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PlayerIconButton(
                            onClick = {
                                locked = true
                                controlsVisible = false
                            },
                            description = "Lock the controls",
                            iconRes = R.drawable.ic_lock
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PlayerIconButton(
                                onClick = { sheet = PlayerSheet.SUBTITLES },
                                description = "Captions",
                                iconRes = R.drawable.ic_subtitles,
                                highlighted = selectedSubtitleId != null
                            )
                            PlayerIconButton(
                                onClick = { sheet = PlayerSheet.AUDIO },
                                description = "Audio track",
                                iconRes = R.drawable.ic_audiotrack
                            )
                            PlayerChip(
                                label = speedLabel(speed),
                                description = "Playback speed",
                                onClick = { sheet = PlayerSheet.SPEED },
                                highlighted = speed != 1f
                            )
                            PlayerChip(
                                label = aspect.label,
                                description = "Screen size",
                                onClick = { sheet = PlayerSheet.ASPECT },
                                highlighted = aspect != PlayerAspect.FIT
                            )
                            PlayerIconButton(
                                onClick = { onEnterPip() },
                                description = "Picture in picture",
                                iconRes = R.drawable.ic_pip
                            )
                            PlayerIconButton(
                                onClick = { onToggleFullscreen() },
                                description = if (fullscreen) "Exit fullscreen" else "Fullscreen",
                                iconRes = if (fullscreen) {
                                    R.drawable.ic_fullscreen_exit
                                } else {
                                    R.drawable.ic_fullscreen
                                }
                            )
                        }
                    }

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

    when (sheet) {
        PlayerSheet.SUBTITLES -> PlayerOptionSheet(
            title = "Captions",
            note = subtitleNotice
                ?: if (subtitles.isEmpty()) "This video has no captions." else null,
            items = listOf(SheetItem(id = SUBTITLE_OFF, label = "Off")) +
                subtitles.map { SheetItem(id = it.id, label = it.label) },
            selectedId = selectedSubtitleId ?: SUBTITLE_OFF,
            onSelect = { id ->
                selectSubtitle(if (id == SUBTITLE_OFF) null else id)
                sheet = null
            },
            onDismiss = { sheet = null }
        )
        PlayerSheet.AUDIO -> PlayerOptionSheet(
            title = "Audio track",
            note = if (audioChoices.size <= 1) {
                if (audioChoices.isEmpty()) {
                    "Audio tracks appear once playback starts."
                } else {
                    "This video has only one audio track."
                }
            } else {
                null
            },
            items = audioChoices.map { SheetItem(id = it.id, label = it.label) },
            selectedId = audioChoices.firstOrNull { it.selected }?.id,
            onSelect = { id ->
                audioChoices.firstOrNull { it.id == id }?.let { selectAudio(it) }
                sheet = null
            },
            onDismiss = { sheet = null }
        )
        PlayerSheet.SPEED -> PlayerOptionSheet(
            title = "Playback speed",
            items = PLAYBACK_SPEEDS.map { SheetItem(id = it.toString(), label = speedLabel(it)) },
            selectedId = speed.toString(),
            onSelect = { id ->
                id.toFloatOrNull()?.let { changeSpeed(it) }
                sheet = null
            },
            onDismiss = { sheet = null }
        )
        PlayerSheet.ASPECT -> PlayerOptionSheet(
            title = "Screen size",
            note = "Fill and the fixed ratios stretch the picture; zoom crops it.",
            items = PlayerAspect.entries.map { SheetItem(id = it.name, label = it.label) },
            selectedId = aspect.name,
            onSelect = { id ->
                PlayerAspect.entries.firstOrNull { it.name == id }?.let { aspect = it }
                sheet = null
            },
            onDismiss = { sheet = null }
        )
        null -> Unit
    }
}

private const val SUBTITLE_OFF = "off"

private data class SeekRipple(val xFraction: Float, val seconds: Int)

private fun bestTrackIndex(group: Tracks.Group): Int {
    var best = 0
    var bestBitrate = -1
    for (index in 0 until group.length) {
        val bitrate = group.getTrackFormat(index).bitrate
        if (bitrate > bestBitrate) {
            bestBitrate = bitrate
            best = index
        }
    }
    return best
}

fun speedLabel(value: Float): String {
    val rounded = (value * 100).roundToInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString() + "x"
    } else {
        rounded.toString() + "x"
    }
}

@Composable
private fun PlayerIconButton(
    onClick: () -> Unit,
    description: String,
    iconRes: Int,
    highlighted: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (highlighted) YtRed else Color(0x66000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun PlayerChip(
    label: String,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (highlighted) YtRed else Color(0x66000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 1.dp)
        )
    }
}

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
