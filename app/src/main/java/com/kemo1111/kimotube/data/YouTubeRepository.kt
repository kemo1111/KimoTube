package com.kemo1111.kimotube.data

import android.util.Log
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

    fun search(query: String): Feed {
        val extractor = service.getSearchExtractor(query)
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
        videoStreams
            .filter { it.isUrl }
            .sortedByDescending { it.height }
            .firstOrNull()
            ?.url
            ?.takeIf { it.isNotBlank() }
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
        private const val TAG = "YouTubeRepository"

        private val HOME_KIOSKS = listOf(
            "Trending",
            "trending_movies_and_shows",
            "trending_music",
            "trending_gaming",
            "trending_podcasts_episodes",
        )

        private val HOME_QUERIES = listOf(
            "trending videos",
            "popular music",
            "live news",
        )
    }
}
