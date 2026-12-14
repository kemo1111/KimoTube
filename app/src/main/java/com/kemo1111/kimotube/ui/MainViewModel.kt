package com.kemo1111.kimotube.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kemo1111.kimotube.data.Feed
import com.kemo1111.kimotube.data.PlaybackOption
import com.kemo1111.kimotube.data.Settings
import com.kemo1111.kimotube.data.VideoCard
import com.kemo1111.kimotube.data.VideoDetails
import com.kemo1111.kimotube.data.YouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    private var activeFeed = FeedTarget.Home
    private var lastWatchUrl: String? = null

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
        _search.value = FeedUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.search(query) } }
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
        _watch.value = WatchUiState.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadVideo(url) } }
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
