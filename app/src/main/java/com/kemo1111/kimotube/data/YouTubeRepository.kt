package com.kemo1111.kimotube.data

import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/**
 * Talks to YouTube through NewPipe Extractor.
 *
 * One feed session is kept at a time (home or search) so that "load more" can
 * continue the list the user is looking at.
 */
class YouTubeRepository {

    private val service get() = ServiceList.YouTube

    private var listExtractor: ListExtractor<InfoItem>? = null
    private var nextPage: Page? = null

    fun loadHome(): Feed {
        return try {
            loadTrending()
        } catch (trendingFailure: Throwable) {
            try {
                search(HOME_FALLBACK_QUERY)
            } catch (searchFailure: Throwable) {
                trendingFailure.addSuppressed(searchFailure)
                throw trendingFailure
            }
        }
    }

    private fun loadTrending(): Feed {
        val kioskList = service.kioskList
        val kioskId = kioskList.availableKiosks.firstOrNull { it.equals("Trending", ignoreCase = true) }
            ?: kioskList.availableKiosks.firstOrNull()
            ?: throw IllegalStateException("YouTube returned no kiosks")
        @Suppress("UNCHECKED_CAST")
        val extractor = kioskList.getExtractorById(kioskId, null) as? ListExtractor<InfoItem>
            ?: throw IllegalStateException("Kiosk \"$kioskId\" is not a list")
        return toFeed(extractor, extractor.initialPage)
    }

    fun search(query: String): Feed {
        val extractor = service.getSearchExtractor(query)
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

    fun loadVideo(url: String): VideoPage {
        val extractor = service.getStreamExtractor(url)
        val info = StreamInfo.getInfo(extractor)
        val related = try {
            extractor.relatedStreams?.items.orEmpty()
                .mapNotNull { (it as? StreamInfoItem)?.toCard() }
        } catch (ignored: Throwable) {
            emptyList()
        }
        return VideoPage(details = info.toDetails(url), related = related)
    }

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
        val sources = ArrayList<PlaybackSource>()
        hlsUrl?.takeIf { it.isNotBlank() }?.let { sources.add(PlaybackSource(it, PlaybackType.HLS)) }
        dashMpdUrl?.takeIf { it.isNotBlank() }
            ?.let { sources.add(PlaybackSource(it, PlaybackType.DASH)) }
        val muxed = videoStreams
            .filter { it.isUrl }
            .sortedByDescending { it.height }
        muxed.firstOrNull()?.url?.takeIf { it.isNotBlank() }
            ?.let { sources.add(PlaybackSource(it, PlaybackType.PROGRESSIVE)) }

        return VideoDetails(
            url = requestedUrl,
            title = name.orEmpty(),
            channelName = uploaderName.orEmpty(),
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
            sources = sources
        )
    }

    private fun List<Image>?.bestUrl(): String? {
        return this
            ?.filter { !it.url.isNullOrBlank() }
            ?.maxByOrNull { if (it.height > 0) it.height else 0 }
            ?.url
    }

    companion object {
        private const val HOME_FALLBACK_QUERY = "trending videos"
    }
}
