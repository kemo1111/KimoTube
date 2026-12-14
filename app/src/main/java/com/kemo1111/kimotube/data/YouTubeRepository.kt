package com.kemo1111.kimotube.data

import android.util.Log
import androidx.media3.common.MimeTypes
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.SubtitlesStream

/**
 * Talks to YouTube through NewPipe Extractor.
 *
 * Two things matter here and are easy to get wrong:
 *  - a list extractor must have fetchPage() called before getInitialPage(), otherwise the
 *    internal response object is still null and every item lookup throws;
 *  - YouTube's own trending kiosk is not always available, so the home feed falls back to a
 *    blend of search feeds instead of showing an error.
 */
class YouTubeRepository {

    private val service get() = ServiceList.YouTube

    private var listExtractor: ListExtractor<InfoItem>? = null
    private var nextPage: Page? = null

    private var channelList: ListExtractor<InfoItem>? = null
    private var channelNext: Page? = null

    private var commentsList: ListExtractor<CommentsInfoItem>? = null
    private var commentsNext: Page? = null

    fun loadHome(): Feed {
        kioskFeed()?.let { return it }
        return blendedSearchFeed()
    }

    /** YouTube's trending kiosks, most representative first. */
    private fun kioskFeed(): Feed? {
        for (kioskId in HOME_KIOSKS) {
            try {
                val extractor = service.kioskList.getExtractorById(kioskId, null)
                    as? ListExtractor<InfoItem> ?: continue
                extractor.fetchPage()
                val page = extractor.initialPage
                val items = page.items.mapNotNull { (it as? StreamInfoItem)?.toCard() }
                if (items.isNotEmpty()) {
                    listExtractor = extractor
                    nextPage = page.nextPage
                    return Feed(items, page.nextPage != null)
                }
                Log.i(TAG, "Kiosk $kioskId returned no items")
            } catch (failure: Throwable) {
                Log.w(TAG, "Kiosk $kioskId unavailable", failure)
            }
        }
        return null
    }

    /**
     * Home feed built from a few broad searches, merged and de-duplicated. Each search is
     * independent, so one failing query does not empty the feed.
     */
    private fun blendedSearchFeed(): Feed {
        val seen = LinkedHashMap<String, VideoCard>()
        var primaryExtractor: ListExtractor<InfoItem>? = null
        var primaryNext: Page? = null
        var lastFailure: Throwable? = null

        for (query in HOME_QUERIES) {
            try {
                val extractor = service.getSearchExtractor(query)
                extractor.fetchPage()
                val page = extractor.initialPage
                if (primaryExtractor == null) {
                    primaryExtractor = extractor
                    primaryNext = page.nextPage
                }
                for (item in page.items) {
                    val card = (item as? StreamInfoItem)?.toCard() ?: continue
                    seen.putIfAbsent(card.url, card)
                }
            } catch (failure: Throwable) {
                lastFailure = failure
                Log.w(TAG, "Home search \"$query\" failed", failure)
            }
        }

        if (seen.isEmpty()) {
            throw lastFailure ?: IllegalStateException("YouTube returned no videos")
        }
        listExtractor = primaryExtractor
        nextPage = primaryNext
        return Feed(seen.values.toList(), primaryNext != null)
    }

    fun search(
        query: String,
        contentFilter: String = "all",
        sortFilter: String = "relevance",
    ): Feed {
        val filters = if (contentFilter == "all") emptyList() else listOf(contentFilter)
        val extractor = service.getSearchExtractor(query, filters, sortFilter)
        extractor.fetchPage()
        return toFeed(extractor, extractor.initialPage)
    }

    fun loadMore(): Feed? {
        val extractor = listExtractor ?: return null
        val page = nextPage ?: return null
        return toFeed(extractor, extractor.getPage(page))
    }

    private fun toFeed(
        extractor: ListExtractor<InfoItem>,
        page: ListExtractor.InfoItemsPage<InfoItem>,
    ): Feed {
        listExtractor = extractor
        nextPage = page.nextPage
        return Feed(
            items = page.items.mapNotNull { (it as? StreamInfoItem)?.toCard() },
            hasMore = page.nextPage != null
        )
    }

    /**
     * Shorts feed: short videos gathered from a couple of searches, since YouTube does not
     * expose a public shorts endpoint through the extractor.
     */
    fun loadShorts(): List<VideoCard> {
        val seen = LinkedHashMap<String, VideoCard>()
        for (query in SHORTS_QUERIES) {
            try {
                val extractor = service.getSearchExtractor(query)
                extractor.fetchPage()
                for (item in extractor.initialPage.items) {
                    val stream = item as? StreamInfoItem ?: continue
                    val looksShort = stream.isShortFormContent ||
                        (stream.duration in 1..MAX_SHORT_SECONDS)
                    if (!looksShort) continue
                    val card = stream.toCard()
                    seen.putIfAbsent(card.url, card)
                }
            } catch (failure: Throwable) {
                Log.w(TAG, "Shorts search failed", failure)
            }
        }
        return seen.values.toList()
    }

    fun loadVideo(url: String): VideoPage {
        val extractor = service.getStreamExtractor(url)
        val info = StreamInfo.getInfo(extractor)
        val related = try {
            extractor.relatedStreams?.items.orEmpty()
                .mapNotNull { (it as? StreamInfoItem)?.toCard() }
        } catch (failure: Throwable) {
            Log.w(TAG, "Related videos unavailable", failure)
            emptyList()
        }
        return VideoPage(details = info.toDetails(url), related = related)
    }


    /** Highest-quality single-file stream, the only kind that can be saved as one file. */
    fun muxedDownloadUrl(videoUrl: String): String? {
        val extractor = service.getStreamExtractor(videoUrl)
        val info = StreamInfo.getInfo(extractor)
        return info.videoStreams
            .filter { it.isUrl && !it.url.isNullOrBlank() }
            .sortedByDescending { it.height }
            .firstOrNull()
            ?.url
    }

    fun channel(url: String): ChannelPage {
        val extractor = service.getChannelExtractor(url)
        val info = ChannelInfo.getInfo(extractor)
        val channelId = info.id.orEmpty()
        val header = ChannelHeader(
            id = channelId,
            name = info.name.orEmpty(),
            avatarUrl = info.avatars.bestUrl(),
            bannerUrl = info.banners.bestUrl(),
            subscriberText = if (info.subscriberCount > 0) {
                "${formatCount(info.subscriberCount)} subscribers"
            } else {
                null
            },
            description = info.description.orEmpty(),
            url = url,
        )
        val videosExtractor = service.getChannelTabExtractorFromId(channelId, "videos")
        videosExtractor.fetchPage()
        val page = videosExtractor.initialPage
        channelList = videosExtractor
        channelNext = page.nextPage
        return ChannelPage(
            header = header,
            videos = page.items.mapNotNull { (it as? StreamInfoItem)?.toCard() },
            hasMore = page.nextPage != null,
        )
    }

    fun channelMore(): Feed? {
        val extractor = channelList ?: return null
        val page = channelNext ?: return null
        val result = extractor.getPage(page)
        channelNext = result.nextPage
        return Feed(
            items = result.items.mapNotNull { (it as? StreamInfoItem)?.toCard() },
            hasMore = result.nextPage != null,
        )
    }

    /** Latest uploads from the channels the user follows, interleaved so no channel dominates. */
    fun subscriptionFeed(): Feed {
        val subscriptions = Subscriptions.all()
        if (subscriptions.isEmpty()) return Feed(emptyList(), false)

        val perChannel = ArrayList<List<VideoCard>>()
        for (subscription in subscriptions.take(MAX_SUBSCRIPTION_CHANNELS)) {
            try {
                val extractor = service.getChannelTabExtractorFromId(subscription.channelId, "videos")
                extractor.fetchPage()
                val videos = extractor.initialPage.items
                    .mapNotNull { (it as? StreamInfoItem)?.toCard() }
                    .take(VIDEOS_PER_CHANNEL)
                if (videos.isNotEmpty()) perChannel.add(videos)
            } catch (failure: Throwable) {
                Log.w(TAG, "Subscription feed failed for a channel", failure)
            }
        }

        val merged = LinkedHashMap<String, VideoCard>()
        val longest = perChannel.maxOfOrNull { it.size } ?: 0
        for (index in 0 until longest) {
            for (videos in perChannel) {
                videos.getOrNull(index)?.let { merged.putIfAbsent(it.url, it) }
            }
        }
        return Feed(merged.values.toList(), false)
    }

    fun comments(videoUrl: String): CommentsPage {
        val extractor = service.getCommentsExtractor(videoUrl)
        if (extractor.isCommentsDisabled) {
            return CommentsPage(emptyList(), false, disabled = true)
        }
        extractor.fetchPage()
        val page = extractor.initialPage
        commentsList = extractor
        commentsNext = page.nextPage
        return CommentsPage(
            comments = page.items.mapNotNull { it.toComment() },
            hasMore = page.nextPage != null,
        )
    }

    fun commentsMore(): CommentsPage? {
        val extractor = commentsList ?: return null
        val page = commentsNext ?: return null
        val result = extractor.getPage(page)
        commentsNext = result.nextPage
        return CommentsPage(
            comments = result.items.mapNotNull { it.toComment() },
            hasMore = result.nextPage != null,
        )
    }

    private fun CommentsInfoItem.toComment(): Comment = Comment(
        author = uploaderName.orEmpty(),
        avatarUrl = uploaderAvatars.bestUrl(),
        text = commentText?.content.orEmpty(),
        likes = if (likeCount > 0) formatCount(likeCount.toLong()) else null,
        age = textualUploadDate.orEmpty(),
    )

    private fun StreamInfoItem.toCard(): VideoCard {
        return VideoCard(
            url = url,
            title = name.orEmpty(),
            thumbnailUrl = thumbnails.bestUrl(),
            channelName = uploaderName.orEmpty(),
            channelAvatarUrl = uploaderAvatars.bestUrl(),
            viewsText = formatViews(viewCount),
            ageText = textualUploadDate.orEmpty(),
            durationText = if (duration > 0) formatDuration(duration) else null,
            isShort = isShortFormContent
        )
    }

    private fun StreamInfo.toDetails(requestedUrl: String): VideoDetails {
        val options = ArrayList<PlaybackOption>()

        val hls = hlsUrl?.takeIf { it.isNotBlank() }
        val dash = dashMpdUrl?.takeIf { it.isNotBlank() }
        when {
            hls != null -> options.add(
                PlaybackOption(
                    id = Settings.QUALITY_AUTO,
                    label = "Auto",
                    detail = "Adapts to your connection",
                    kind = PlaybackKind.AUTO_HLS,
                    videoUrl = hls,
                )
            )
            dash != null -> options.add(
                PlaybackOption(
                    id = Settings.QUALITY_AUTO,
                    label = "Auto",
                    detail = "Adapts to your connection",
                    kind = PlaybackKind.AUTO_DASH,
                    videoUrl = dash,
                )
            )
        }

        val playableAudio = audioStreams.filter { it.isUrl && !it.url.isNullOrBlank() }
        val bestAudio = playableAudio.maxByOrNull { it.averageBitrate }
        val audioKbps = (bestAudio?.averageBitrate ?: 0) / 1000

        val seenHeights = HashSet<Int>()
        videoOnlyStreams
            .filter { it.isUrl && !it.url.isNullOrBlank() && it.height > 0 }
            .sortedWith(
                compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> { it.height }
                    .thenByDescending { it.fps }
            )
            .forEach { video ->
                if (!seenHeights.add(video.height)) return@forEach
                val audioUrl = bestAudio?.url ?: return@forEach
                val fpsText = if (video.fps > 30) video.fps.toString() else ""
                val parts = ArrayList<String>()
                if (video.fps > 0) parts.add("${video.fps} fps")
                if (video.bitrate > 0) parts.add("${video.bitrate / 1000} kbps")
                parts.add("video + audio")
                options.add(
                    PlaybackOption(
                        id = "v${video.height}",
                        label = "${video.height}p$fpsText",
                        detail = parts.joinToString(" · "),
                        kind = PlaybackKind.MERGED,
                        videoUrl = video.url,
                        audioUrl = audioUrl,
                        height = video.height,
                        fps = video.fps,
                        bitrateKbps = video.bitrate / 1000,
                        videoOnly = true,
                    )
                )
            }

        videoStreams
            .filter { it.isUrl && !it.url.isNullOrBlank() && it.height > 0 }
            .sortedByDescending { it.height }
            .forEach { video ->
                if (!seenHeights.add(video.height)) return@forEach
                options.add(
                    PlaybackOption(
                        id = "m${video.height}",
                        label = "${video.height}p",
                        detail = "single file · ${video.bitrate / 1000} kbps",
                        kind = PlaybackKind.PROGRESSIVE,
                        videoUrl = video.url,
                        height = video.height,
                        fps = video.fps,
                        bitrateKbps = video.bitrate / 1000,
                    )
                )
            }

        bestAudio?.url?.takeIf { it.isNotBlank() }?.let { audioUrl ->
            options.add(
                PlaybackOption(
                    id = Settings.QUALITY_AUDIO,
                    label = "Audio only",
                    detail = "$audioKbps kbps · no video",
                    kind = PlaybackKind.AUDIO_ONLY,
                    audioUrl = audioUrl,
                    bitrateKbps = audioKbps,
                )
            )
        }

        if (options.isEmpty()) {
            throw IllegalStateException("YouTube returned no playable streams for this video")
        }

        return VideoDetails(
            url = requestedUrl,
            title = name.orEmpty(),
            channelName = uploaderName.orEmpty(),
            channelUrl = uploaderUrl.orEmpty(),
            channelAvatarUrl = uploaderAvatars.bestUrl(),
            viewsText = formatViews(viewCount),
            ageText = textualUploadDate.orEmpty(),
            likesText = if (likeCount > 0) formatCount(likeCount) else null,
            subscribersText = if (uploaderSubscriberCount > 0) {
                "${formatCount(uploaderSubscriberCount)} subscribers"
            } else {
                null
            },
            description = description?.content.orEmpty(),
            options = options,
            subtitles = subtitleTracks(),
        )
    }

    /**
     * The caption tracks YouTube offers for this video.
     *
     * Only the formats the player can render are kept (WebVTT and TTML). YouTube also lists
     * transcript-only formats for the same languages; those are dropped rather than shown as
     * tracks that would never display anything.
     */
    private fun StreamInfo.subtitleTracks(): List<SubtitleTrack> {
        val streams: List<SubtitlesStream> = runCatching { subtitles }.getOrElse {
            Log.w(TAG, "Could not read subtitles: ${it.javaClass.simpleName}")
            return emptyList()
        }
        val tracks = LinkedHashMap<String, SubtitleTrack>()
        for (stream in streams) {
            val url = stream.url.orEmpty()
            if (url.isBlank()) continue
            val mime = when (stream.format) {
                MediaFormat.VTT -> MimeTypes.TEXT_VTT
                MediaFormat.TTML -> MimeTypes.APPLICATION_TTML
                else -> null
            } ?: continue
            val tag = stream.languageTag.orEmpty().ifBlank { stream.locale?.toLanguageTag().orEmpty() }
            val name = stream.displayLanguageName.orEmpty().ifBlank { tag.ifBlank { "Unknown" } }
            val auto = stream.isAutoGenerated
            val id = "sub:" + tag + ":" + if (auto) "auto" else "manual"
            if (tracks.containsKey(id)) continue
            tracks[id] = SubtitleTrack(
                id = id,
                languageTag = tag,
                label = if (auto) "$name (auto)" else name,
                url = url,
                mimeType = mime,
                isAutoGenerated = auto,
            )
        }
        return tracks.values.sortedWith(
            compareBy<SubtitleTrack>({ it.isAutoGenerated }, { it.label.lowercase() })
        )
    }

    private fun List<Image>?.bestUrl(): String? {
        return this
            ?.filter { !it.url.isNullOrBlank() }
            ?.maxByOrNull { if (it.height > 0) it.height else 0 }
            ?.url
    }

    companion object {
        private const val TAG = "YouTubeRepository"

        private val HOME_KIOSKS = listOf(
            "Trending",
            "trending_movies_and_shows",
            "trending_music",
            "trending_gaming",
            "trending_podcasts_episodes",
        )

        private const val MAX_SHORT_SECONDS = 90L
        private const val MAX_SUBSCRIPTION_CHANNELS = 12
        private const val VIDEOS_PER_CHANNEL = 6

        private val SHORTS_QUERIES = listOf("#shorts", "shorts")

        private val HOME_QUERIES = listOf(
            "trending videos",
            "popular music",
            "live news",
        )
    }
}
