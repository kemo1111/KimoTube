package com.kemo1111.kimotube.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.net.Uri
import com.kemo1111.kimotube.data.ChannelHeader
import com.kemo1111.kimotube.data.DownloadEntry
import com.kemo1111.kimotube.data.Downloads
import com.kemo1111.kimotube.data.History
import com.kemo1111.kimotube.data.PlaybackKind
import com.kemo1111.kimotube.data.PlaybackOption
import com.kemo1111.kimotube.data.Playlist
import com.kemo1111.kimotube.data.Playlists
import com.kemo1111.kimotube.data.StoredVideo
import com.kemo1111.kimotube.data.VideoDownloader
import com.kemo1111.kimotube.data.Comment
import com.kemo1111.kimotube.data.Feed
import com.kemo1111.kimotube.data.Settings
import com.kemo1111.kimotube.data.Subscription
import com.kemo1111.kimotube.data.Subscriptions
import com.kemo1111.kimotube.data.VideoCard
import com.kemo1111.kimotube.data.VideoDetails
import com.kemo1111.kimotube.data.YouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import kotlin.math.abs

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Error(val message: String) : FeedUiState
    data class Content(
        val items: List<VideoCard>,
        val loadingMore: Boolean = false,
        val hasMore: Boolean = false,
    ) : FeedUiState
}

sealed interface WatchUiState {
    data object Idle : WatchUiState
    data object Loading : WatchUiState
    data class Error(val message: String) : WatchUiState
    data class Content(
        val details: VideoDetails,
        val related: List<VideoCard>,
        val selectedOptionId: String,
    ) : WatchUiState {
        val selectedOption: PlaybackOption?
            get() = details.options.firstOrNull { it.id == selectedOptionId }
                ?: details.options.firstOrNull()
    }
}

sealed interface ChannelUiState {
    data object Idle : ChannelUiState
    data object Loading : ChannelUiState
    data class Error(val message: String) : ChannelUiState
    data class Content(
        val header: ChannelHeader,
        val videos: List<VideoCard>,
        val loadingMore: Boolean = false,
        val hasMore: Boolean = false,
    ) : ChannelUiState
}

sealed interface CommentsUiState {
    data object Idle : CommentsUiState
    data object Loading : CommentsUiState
    data class Error(val message: String) : CommentsUiState
    data class Content(
        val comments: List<Comment>,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
        val disabled: Boolean = false,
    ) : CommentsUiState
}

private enum class FeedTarget { Home, Search }

class MainViewModel : ViewModel() {

    private val repository = YouTubeRepository()

    private val _home = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val home: StateFlow<FeedUiState> = _home.asStateFlow()

    private val _search = MutableStateFlow<FeedUiState>(FeedUiState.Content(emptyList()))
    val search: StateFlow<FeedUiState> = _search.asStateFlow()

    private val _watch = MutableStateFlow<WatchUiState>(WatchUiState.Idle)
    val watch: StateFlow<WatchUiState> = _watch.asStateFlow()

    private val _shorts = MutableStateFlow<List<VideoCard>>(emptyList())
    val shorts: StateFlow<List<VideoCard>> = _shorts.asStateFlow()

    private val _shortsLoading = MutableStateFlow(false)
    val shortsLoading: StateFlow<Boolean> = _shortsLoading.asStateFlow()

    private val _shortsError = MutableStateFlow<String?>(null)
    val shortsError: StateFlow<String?> = _shortsError.asStateFlow()

    private val _shortDetails = MutableStateFlow<Map<String, VideoDetails>>(emptyMap())
    val shortDetails: StateFlow<Map<String, VideoDetails>> = _shortDetails.asStateFlow()

    private val _channel = MutableStateFlow<ChannelUiState>(ChannelUiState.Idle)
    val channel: StateFlow<ChannelUiState> = _channel.asStateFlow()

    private val _comments = MutableStateFlow<CommentsUiState>(CommentsUiState.Idle)
    val comments: StateFlow<CommentsUiState> = _comments.asStateFlow()

    private val _subscriptionsFeed = MutableStateFlow<FeedUiState>(FeedUiState.Content(emptyList()))
    val subscriptionsFeed: StateFlow<FeedUiState> = _subscriptionsFeed.asStateFlow()

    private val _subscribedUrls = MutableStateFlow(Subscriptions.all().map { it.url }.toSet())
    val subscribedUrls: StateFlow<Set<String>> = _subscribedUrls.asStateFlow()

    private val _themeMode = MutableStateFlow(Settings.themeMode)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _qualityPreference = MutableStateFlow(Settings.preferredQuality)
    val qualityPreference: StateFlow<String> = _qualityPreference.asStateFlow()

    private val _homeRefreshing = MutableStateFlow(false)
    val homeRefreshing: StateFlow<Boolean> = _homeRefreshing.asStateFlow()

    private val _searchRefreshing = MutableStateFlow(false)
    val searchRefreshing: StateFlow<Boolean> = _searchRefreshing.asStateFlow()

    private val _subscriptionsRefreshing = MutableStateFlow(false)
    val subscriptionsRefreshing: StateFlow<Boolean> = _subscriptionsRefreshing.asStateFlow()

    private val _channelRefreshing = MutableStateFlow(false)
    val channelRefreshing: StateFlow<Boolean> = _channelRefreshing.asStateFlow()

    /** The video that keeps playing in the mini player after leaving the watch screen. */
    private val _miniPlayer = MutableStateFlow<WatchUiState.Content?>(null)
    val miniPlayer: StateFlow<WatchUiState.Content?> = _miniPlayer.asStateFlow()

    private val _localePreference = MutableStateFlow(
        if (Settings.contentLanguage.isBlank()) "" else Settings.contentLanguage + "|" + Settings.contentCountry
    )
    val localePreference: StateFlow<String> = _localePreference.asStateFlow()

    private val _searchFilter = MutableStateFlow(Settings.searchContentFilter)
    val searchFilter: StateFlow<String> = _searchFilter.asStateFlow()

    private val _searchSort = MutableStateFlow(Settings.searchSort)
    val searchSort: StateFlow<String> = _searchSort.asStateFlow()

    private val _history = MutableStateFlow(History.all())
    val history: StateFlow<List<StoredVideo>> = _history.asStateFlow()

    private val _playlists = MutableStateFlow(Playlists.all())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _downloads = MutableStateFlow(Downloads.all())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val _libraryMessage = MutableStateFlow<String?>(null)
    val libraryMessage: StateFlow<String?> = _libraryMessage.asStateFlow()

    private var activeFeed = FeedTarget.Home
    private var lastWatchUrl: String? = null
    private var lastQuery: String = ""
    private var lastChannelUrl: String = ""

    init {
        loadHome()
    }

    fun loadHome() {
        activeFeed = FeedTarget.Home
        _home.value = FeedUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadHome() } }
            _home.value = result.toFeedState()
        }
    }

    fun search(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        activeFeed = FeedTarget.Search
        lastQuery = query
        _search.value = FeedUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.search(
                        query = query,
                        contentFilter = Settings.searchContentFilter,
                        sortFilter = Settings.searchSort,
                    )
                }
            }
            _search.value = result.toFeedState()
        }
    }

    fun loadMore() {
        val target = activeFeed
        val current = stateFor(target)
        if (current !is FeedUiState.Content || current.loadingMore || !current.hasMore) return
        setFeed(target, current.copy(loadingMore = true))
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) { runCatching { repository.loadMore() }.getOrNull() }
            val latest = stateFor(target)
            if (latest !is FeedUiState.Content) return@launch
            if (next == null) {
                setFeed(target, latest.copy(loadingMore = false, hasMore = false))
            } else {
                setFeed(target, FeedUiState.Content(latest.items + next.items, false, next.hasMore))
            }
        }
    }

    fun openVideo(url: String) {
        lastWatchUrl = url
        _miniPlayer.value = null
        _watch.value = WatchUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadVideo(url) } }
            result.onSuccess { page ->
                History.add(
                    StoredVideo(
                        url = page.details.url,
                        title = page.details.title,
                        channelName = page.details.channelName,
                        thumbnailUrl = page.details.channelAvatarUrl,
                        durationText = null,
                    )
                )
                refreshLibrary()
            }
            _watch.value = result.fold(
                onSuccess = { page ->
                    WatchUiState.Content(
                        details = page.details,
                        related = page.related,
                        selectedOptionId = initialOptionId(page.details.options),
                    )
                },
                onFailure = { WatchUiState.Error(it.readableMessage()) }
            )
        }
    }

    fun retryVideo() {
        lastWatchUrl?.let { openVideo(it) }
    }

    fun closeVideo() {
        _watch.value = WatchUiState.Idle
    }

    /** Leaves the watch screen but keeps the video playing in the mini player. */
    fun minimizeVideo() {
        val current = _watch.value
        if (current is WatchUiState.Content) _miniPlayer.value = current
        _watch.value = WatchUiState.Idle
    }

    fun restoreMiniPlayer() {
        val current = _miniPlayer.value ?: return
        _watch.value = current
        _miniPlayer.value = null
    }

    fun closeMiniPlayer() {
        _miniPlayer.value = null
        _watch.value = WatchUiState.Idle
    }

    /** Pull-to-refresh for the home feed: keeps what is on screen until the new list arrives. */
    fun refreshHome() {
        if (_homeRefreshing.value) return
        _homeRefreshing.value = true
        activeFeed = FeedTarget.Home
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadHome() } }
            result.onSuccess { feed ->
                _home.value = FeedUiState.Content(feed.items, false, feed.hasMore)
            }.onFailure { error ->
                if (_home.value !is FeedUiState.Content) {
                    _home.value = FeedUiState.Error(error.readableMessage())
                }
            }
            _homeRefreshing.value = false
        }
    }

    fun refreshSearch() {
        val query = lastQuery.trim()
        if (query.isEmpty() || _searchRefreshing.value) return
        _searchRefreshing.value = true
        activeFeed = FeedTarget.Search
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.search(
                        query = query,
                        contentFilter = Settings.searchContentFilter,
                        sortFilter = Settings.searchSort,
                    )
                }
            }
            result.onSuccess { feed ->
                _search.value = FeedUiState.Content(feed.items, false, feed.hasMore)
            }.onFailure { error ->
                if (_search.value !is FeedUiState.Content) {
                    _search.value = FeedUiState.Error(error.readableMessage())
                }
            }
            _searchRefreshing.value = false
        }
    }

    fun refreshSubscriptionsFeed() {
        if (_subscriptionsRefreshing.value) return
        _subscriptionsRefreshing.value = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.subscriptionFeed() } }
            result.onSuccess { feed ->
                _subscriptionsFeed.value = FeedUiState.Content(feed.items, false, false)
            }.onFailure { error ->
                if (_subscriptionsFeed.value !is FeedUiState.Content) {
                    _subscriptionsFeed.value = FeedUiState.Error(error.readableMessage())
                }
            }
            _subscriptionsRefreshing.value = false
        }
    }

    fun refreshChannel() {
        val url = lastChannelUrl
        if (url.isBlank() || _channelRefreshing.value) return
        _channelRefreshing.value = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.channel(url) } }
            result.onSuccess { page ->
                _channel.value = ChannelUiState.Content(page.header, page.videos, false, page.hasMore)
            }.onFailure { error ->
                if (_channel.value !is ChannelUiState.Content) {
                    _channel.value = ChannelUiState.Error(error.readableMessage())
                }
            }
            _channelRefreshing.value = false
        }
    }

    /** Remember the quality the user picked and apply it to the video on screen now. */
    fun selectQuality(optionId: String) {
        Settings.preferredQuality = optionId
        val current = _watch.value
        if (current is WatchUiState.Content) {
            _watch.value = current.copy(selectedOptionId = optionId)
        }
    }

    fun loadShorts() {
        if (_shortsLoading.value) return
        _shortsLoading.value = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadShorts() } }
            result.fold(
                onSuccess = { cards ->
                    if (cards.isNotEmpty()) _shorts.value = cards
                    _shortsError.value = null
                },
                onFailure = { _shortsError.value = it.readableMessage() }
            )
            _shortsLoading.value = false
        }
    }

    fun openShort(url: String) {
        if (_shortDetails.value.containsKey(url)) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadVideo(url) } }
            result.onSuccess { page ->
                _shortDetails.value = _shortDetails.value + (url to page.details)
            }
        }
    }


    fun openChannel(url: String) {
        if (url.isBlank()) return
        lastChannelUrl = url
        _channel.value = ChannelUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.channel(url) } }
            _channel.value = result.fold(
                onSuccess = { page ->
                    ChannelUiState.Content(page.header, page.videos, false, page.hasMore)
                },
                onFailure = { ChannelUiState.Error(it.readableMessage()) }
            )
        }
    }

    fun closeChannel() {
        _channel.value = ChannelUiState.Idle
    }

    fun loadMoreChannel() {
        val current = _channel.value
        if (current !is ChannelUiState.Content || current.loadingMore || !current.hasMore) return
        _channel.value = current.copy(loadingMore = true)
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) { runCatching { repository.channelMore() }.getOrNull() }
            val latest = _channel.value
            if (latest !is ChannelUiState.Content) return@launch
            if (next == null) {
                _channel.value = latest.copy(loadingMore = false, hasMore = false)
            } else {
                _channel.value = latest.copy(
                    videos = latest.videos + next.items,
                    loadingMore = false,
                    hasMore = next.hasMore,
                )
            }
        }
    }

    fun loadComments(videoUrl: String) {
        _comments.value = CommentsUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.comments(videoUrl) } }
            _comments.value = result.fold(
                onSuccess = { page ->
                    CommentsUiState.Content(page.comments, page.hasMore, false, page.disabled)
                },
                onFailure = { CommentsUiState.Error(it.readableMessage()) }
            )
        }
    }

    fun loadMoreComments() {
        val current = _comments.value
        if (current !is CommentsUiState.Content || current.loadingMore || !current.hasMore) return
        _comments.value = current.copy(loadingMore = true)
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) { runCatching { repository.commentsMore() }.getOrNull() }
            val latest = _comments.value
            if (latest !is CommentsUiState.Content) return@launch
            if (next == null) {
                _comments.value = latest.copy(loadingMore = false, hasMore = false)
            } else {
                _comments.value = latest.copy(
                    comments = latest.comments + next.comments,
                    loadingMore = false,
                    hasMore = next.hasMore,
                )
            }
        }
    }

    fun loadSubscriptionsFeed() {
        _subscriptionsFeed.value = FeedUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.subscriptionFeed() } }
            _subscriptionsFeed.value = result.fold(
                onSuccess = { FeedUiState.Content(it.items, false, false) },
                onFailure = { FeedUiState.Error(it.readableMessage()) }
            )
        }
    }

    /** Subscribe or unsubscribe from a channel we only know by URL (from a video). */
    fun toggleSubscriptionFromVideo(url: String, name: String, avatarUrl: String?) {
        viewModelScope.launch {
            val subscription = withContext(Dispatchers.IO) {
                runCatching {
                    val page = repository.channel(url)
                    Subscription(
                        channelId = page.header.id,
                        name = page.header.name.ifBlank { name },
                        avatarUrl = page.header.avatarUrl ?: avatarUrl,
                        url = url,
                    )
                }.getOrElse {
                    Subscription(channelId = url, name = name, avatarUrl = avatarUrl, url = url)
                }
            }
            Subscriptions.toggle(subscription)
            refreshSubscriptions()
        }
    }

    fun toggleSubscription(header: ChannelHeader) {
        Subscriptions.toggle(
            Subscription(
                channelId = header.id,
                name = header.name,
                avatarUrl = header.avatarUrl,
                url = header.url,
            )
        )
        refreshSubscriptions()
    }

    fun refreshSubscriptions() {
        _subscribedUrls.value = Subscriptions.all().map { it.url }.toSet()
    }


    fun refreshLibrary() {
        _history.value = History.all()
        _playlists.value = Playlists.all()
        _downloads.value = Downloads.all()
    }

    fun consumeLibraryMessage() {
        _libraryMessage.value = null
    }

    fun downloadVideo(context: Context, details: VideoDetails) {
        viewModelScope.launch {
            val url = withContext(Dispatchers.IO) {
                runCatching { repository.muxedDownloadUrl(details.url) }.getOrNull()
            }
            if (url.isNullOrBlank()) {
                _libraryMessage.value = "This video has no single-file stream to download."
                return@launch
            }
            val entry = runCatching { VideoDownloader.start(context, details, url) }.getOrNull()
            refreshLibrary()
            _libraryMessage.value = if (entry != null) {
                "Downloading. It appears under Downloads when finished."
            } else {
                "Could not start the download."
            }
        }
    }

    fun addToPlaylist(playlistId: String, details: VideoDetails) {
        Playlists.add(
            playlistId,
            StoredVideo(
                url = details.url,
                title = details.title,
                channelName = details.channelName,
                thumbnailUrl = details.channelAvatarUrl,
                durationText = null,
            )
        )
        refreshLibrary()
        _libraryMessage.value = "Added to playlist."
    }

    fun createPlaylistWith(name: String, details: VideoDetails) {
        Playlists.create(
            name,
            StoredVideo(
                url = details.url,
                title = details.title,
                channelName = details.channelName,
                thumbnailUrl = details.channelAvatarUrl,
                durationText = null,
            )
        )
        refreshLibrary()
        _libraryMessage.value = "Playlist created."
    }

    fun deletePlaylist(playlistId: String) {
        Playlists.delete(playlistId)
        refreshLibrary()
    }

    fun clearHistory() {
        History.clear()
        refreshLibrary()
    }

    fun removeDownload(entry: DownloadEntry) {
        runCatching { java.io.File(entry.filePath).delete() }
        Downloads.remove(entry.videoUrl)
        refreshLibrary()
    }

    /** Plays a downloaded file through the same watch screen. */
    fun playDownload(entry: DownloadEntry) {
        val file = java.io.File(entry.filePath)
        if (!file.exists()) {
            _libraryMessage.value = "That file is gone. Download it again."
            return
        }
        val option = PlaybackOption(
            id = "file",
            label = "Downloaded",
            detail = "plays from this device",
            kind = PlaybackKind.PROGRESSIVE,
            videoUrl = Uri.fromFile(file).toString(),
        )
        _watch.value = WatchUiState.Content(
            details = VideoDetails(
                url = entry.videoUrl,
                title = entry.title,
                channelName = entry.channelName,
                channelUrl = "",
                channelAvatarUrl = entry.thumbnailUrl,
                viewsText = "",
                ageText = "Downloaded",
                likesText = null,
                subscribersText = null,
                description = "Saved on this device.",
                options = listOf(option),
            ),
            related = emptyList(),
            selectedOptionId = "file",
        )
    }


    fun setTheme(mode: String) {
        Settings.themeMode = mode
        _themeMode.value = mode
    }

    fun setDefaultQuality(optionId: String) {
        Settings.preferredQuality = optionId
        _qualityPreference.value = optionId
    }

    fun setLocale(preference: String) {
        val parts = preference.split("|")
        val language = parts.getOrNull(0).orEmpty()
        val country = parts.getOrNull(1).orEmpty()
        Settings.contentLanguage = language
        Settings.contentCountry = country
        _localePreference.value = preference
        val downloader = NewPipe.getDownloader() ?: return
        if (language.isBlank() || country.isBlank()) {
            val locale = java.util.Locale.getDefault()
            NewPipe.init(
                downloader,
                Localization(locale.language.ifBlank { "en" }, locale.country.ifBlank { "US" }),
                ContentCountry(locale.country.ifBlank { "US" })
            )
        } else {
            NewPipe.init(downloader, Localization(language, country), ContentCountry(country))
        }
    }

    fun setSearchPreferences(contentFilter: String, sort: String) {
        Settings.searchContentFilter = contentFilter
        Settings.searchSort = sort
        _searchFilter.value = contentFilter
        _searchSort.value = sort
    }

    fun clearCache(context: Context) {
        val files = context.cacheDir.listFiles()
        var removed = 0
        files?.forEach { file -> if (file.deleteRecursively()) removed++ }
        _libraryMessage.value = "Cleared " + removed + " cached files."
    }

    private fun initialOptionId(options: List<PlaybackOption>): String {
        if (options.isEmpty()) return Settings.QUALITY_AUTO
        val preference = Settings.preferredQuality
        if (preference == Settings.QUALITY_AUTO) {
            return options.firstOrNull { it.id == Settings.QUALITY_AUTO }?.id ?: options.first().id
        }
        options.firstOrNull { it.id == preference }?.let { return it.id }
        if (preference == Settings.QUALITY_AUDIO) {
            return options.firstOrNull { it.isAudioOnly }?.id ?: options.first().id
        }
        val wanted = preference.drop(1).toIntOrNull() ?: return options.first().id
        return options
            .filter { it.height > 0 }
            .minByOrNull { abs(it.height - wanted) }
            ?.id
            ?: options.first().id
    }

    private fun stateFor(target: FeedTarget): FeedUiState = when (target) {
        FeedTarget.Home -> _home.value
        FeedTarget.Search -> _search.value
    }

    private fun setFeed(target: FeedTarget, state: FeedUiState) {
        when (target) {
            FeedTarget.Home -> _home.value = state
            FeedTarget.Search -> _search.value = state
        }
    }

    private fun Result<Feed>.toFeedState(): FeedUiState = fold(
        onSuccess = { FeedUiState.Content(it.items, false, it.hasMore) },
        onFailure = { FeedUiState.Error(it.readableMessage()) }
    )
}

internal fun Throwable.readableMessage(): String {
    Log.e("KimoTube", "YouTube request failed", this)
    return when (this) {
        is ReCaptchaException ->
            "YouTube wants to check this isn't a bot. Try again in a few minutes."
        is AgeRestrictedContentException ->
            "This video is age-restricted, so it can't play here."
        is ContentNotAvailableException ->
            "This video isn't available any more."
        is ExtractionException ->
            "YouTube returned something unexpected. Tap Retry."
        is IOException ->
            "No internet connection. Check your network and tap Retry."
        else ->
            "Something went wrong talking to YouTube. Tap Retry."
    }
}
