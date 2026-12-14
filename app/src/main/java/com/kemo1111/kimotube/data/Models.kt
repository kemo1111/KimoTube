package com.kemo1111.kimotube.data

enum class PlaybackType { HLS, DASH, PROGRESSIVE }

data class PlaybackSource(val url: String, val type: PlaybackType)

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
    val channelAvatarUrl: String?,
    val viewsText: String,
    val ageText: String,
    val likesText: String?,
    val subscribersText: String?,
    val description: String,
    val sources: List<PlaybackSource>,
)

data class VideoPage(val details: VideoDetails, val related: List<VideoCard>)
