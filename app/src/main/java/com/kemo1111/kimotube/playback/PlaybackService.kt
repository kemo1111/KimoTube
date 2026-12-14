package com.kemo1111.kimotube.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.kemo1111.kimotube.MainActivity
import com.kemo1111.kimotube.data.NewPipeDownloader

/**
 * Hosts playback so audio keeps going when the app is in the background, with the
 * media notification and lock screen controls that come with a media session.
 *
 * Caption tracks are handed to the player up front, so switching between them later is a
 * track selection change rather than a fresh load and a lost position.
 */
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(COMMAND_SET_SOURCE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == COMMAND_SET_SOURCE) {
                    applySource(args)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return Futures.immediateFuture(
                    SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED)
                )
            }
        }

        session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .setCallback(callback)
            .build()
    }

    @Suppress("DEPRECATION")
    private fun applySource(args: Bundle) {
        val exoPlayer = player ?: return
        val kind = args.getString(ARG_KIND).orEmpty()
        val videoUrl = args.getString(ARG_VIDEO_URL).orEmpty()
        val audioUrl = args.getString(ARG_AUDIO_URL).orEmpty()
        val title = args.getString(ARG_TITLE).orEmpty()
        val startPosition = args.getLong(ARG_POSITION_MS, 0L)

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(NewPipeDownloader.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(20_000)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val metadata = MediaMetadata.Builder().setTitle(title).build()
        // The screen builds the same key from the same fields and skips re-sending a source
        // that is already playing, so coming back from the mini player does not restart it.
        val mediaId = "$kind|$videoUrl|$audioUrl"

        fun mediaItem(url: String) = MediaItem.Builder()
            .setUri(url)
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()

        fun progressive(url: String) = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(mediaItem(url))

        val base: MediaSource = when (kind) {
            "AUTO_HLS" -> HlsMediaSource.Factory(dataSourceFactory)
                .createMediaSource(mediaItem(videoUrl))
            "AUTO_DASH" -> DashMediaSource.Factory(dataSourceFactory)
                .createMediaSource(mediaItem(videoUrl))
            "PROGRESSIVE" -> progressive(videoUrl)
            "MERGED" -> MergingMediaSource(progressive(videoUrl), progressive(audioUrl))
            "AUDIO_ONLY" -> progressive(audioUrl)
            else -> progressive(videoUrl)
        }

        val subtitleBundles: List<Bundle> =
            args.getParcelableArrayList<Bundle>(ARG_SUBTITLES).orEmpty().filterNotNull()
        val subtitleSources = subtitleBundles.mapNotNull { bundle ->
            val url = bundle.getString(ARG_SUB_URL).orEmpty()
            if (url.isBlank()) return@mapNotNull null
            val configuration = MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
                .setId(bundle.getString(ARG_SUB_ID).orEmpty())
                .setMimeType(bundle.getString(ARG_SUB_MIME).orEmpty())
                .setLanguage(bundle.getString(ARG_SUB_LANGUAGE))
                .setLabel(bundle.getString(ARG_SUB_LABEL))
                .setSelectionFlags(0)
                .build()
            SingleSampleMediaSource.Factory(dataSourceFactory)
                .setTreatLoadErrorsAsEndOfStream(true)
                .createMediaSource(configuration, C.TIME_UNSET)
        }

        val source: MediaSource = if (subtitleSources.isEmpty()) {
            base
        } else {
            MergingMediaSource(*(listOf(base) + subtitleSources).toTypedArray())
        }

        exoPlayer.setMediaSource(source, startPosition)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exoPlayer = player
        if (exoPlayer == null || !exoPlayer.playWhenReady || exoPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val COMMAND_SET_SOURCE = "com.kemo1111.kimotube.SET_SOURCE"
        const val ARG_KIND = "kind"
        const val ARG_VIDEO_URL = "videoUrl"
        const val ARG_AUDIO_URL = "audioUrl"
        const val ARG_TITLE = "title"
        const val ARG_POSITION_MS = "positionMs"
        const val ARG_SUBTITLES = "subtitles"
        const val ARG_SUB_ID = "id"
        const val ARG_SUB_URL = "url"
        const val ARG_SUB_MIME = "mime"
        const val ARG_SUB_LANGUAGE = "language"
        const val ARG_SUB_LABEL = "label"

        /** The key the player and the screen both use to recognise the same stream. */
        fun sourceKey(kind: String, videoUrl: String?, audioUrl: String?): String =
            kind + "|" + videoUrl.orEmpty() + "|" + audioUrl.orEmpty()
    }
}
