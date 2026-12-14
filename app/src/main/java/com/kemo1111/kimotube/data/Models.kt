package com.kemo1111.kimotube.data

enum class PlaybackKind { AUTO_HLS, AUTO_DASH, PROGRESSIVE, MERGED, AUDIO_ONLY }

/**
 * One entry of the quality menu.
 *
 * PROGRESSIVE and MERGED options play a concrete stream; AUTO_* hand YouTube's adaptive
 * manifest to the player; AUDIO_ONLY plays sound with no picture.
 */
data class PlaybackOption(
    val id: String,
    val label: String,
    val detail: String,
    val kind: PlaybackKind,
    val videoUrl: String? = null,
    val audioUrl: String? = null,
    val height: Int = 0,
    val fps: Int = 0,
    val bitrateKbps: Int = 0,
    val videoOnly: Boolean = false,
) {
    val isAudioOnly: Boolean get() = kind == PlaybackKind.AUDIO_ONLY
}

data class VideoCard(
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val channelName: String,
    val channelAvatarUrl: String?,
    val viewsText: String,
    val ageText: String,
    val durationText: String?,
    val isShort: Boolean,
)

data class Feed(val items: List<VideoCard>, val hasMore: Boolean)

data class VideoDetails(
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelAvatarUrl: String?,
    val viewsText: String,
    val ageText: String,
    val likesText: String?,
    val subscribersText: String?,
    val description: String,
    val options: List<PlaybackOption>,
)

data class VideoPage(val details: VideoDetails, val related: List<VideoCard>)

data class ChannelHeader(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscriberText: String?,
    val description: String,
    val url: String,
)

data class ChannelPage(
    val header: ChannelHeader,
    val videos: List<VideoCard>,
    val hasMore: Boolean,
)

data class Comment(
    val author: String,
    val avatarUrl: String?,
    val text: String,
    val likes: String?,
    val age: String,
)

data class CommentsPage(
    val comments: List<Comment>,
    val hasMore: Boolean,
    val disabled: Boolean = false,
)
