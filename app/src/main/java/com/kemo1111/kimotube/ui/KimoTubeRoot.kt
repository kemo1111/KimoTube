package com.kemo1111.kimotube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import com.kemo1111.kimotube.ui.components.KimoTubeBottomBar
import com.kemo1111.kimotube.ui.components.MiniPlayerBar
import com.kemo1111.kimotube.ui.components.rememberPlaybackController
import com.kemo1111.kimotube.ui.components.KimoTubeTopBar
import com.kemo1111.kimotube.ui.screens.HomeScreen
import com.kemo1111.kimotube.ui.screens.ChannelScreen
import com.kemo1111.kimotube.ui.screens.LibraryScreen
import com.kemo1111.kimotube.ui.screens.SearchScreen
import com.kemo1111.kimotube.ui.screens.SettingsScreen
import com.kemo1111.kimotube.ui.screens.ShortsScreen
import com.kemo1111.kimotube.ui.screens.SubscriptionsScreen
import com.kemo1111.kimotube.ui.screens.WatchScreen
import com.kemo1111.kimotube.ui.enterPlayerPip
import com.kemo1111.kimotube.ui.findActivity
import com.kemo1111.kimotube.ui.theme.YtBackground
import kotlinx.coroutines.delay

@Composable
fun KimoTubeRoot(viewModel: MainViewModel = viewModel()) {
    val homeState by viewModel.home.collectAsState()
    val searchState by viewModel.search.collectAsState()
    val watchState by viewModel.watch.collectAsState()
    val shortsItems by viewModel.shorts.collectAsState()
    val shortsDetails by viewModel.shortDetails.collectAsState()
    val shortsLoading by viewModel.shortsLoading.collectAsState()
    val shortsError by viewModel.shortsError.collectAsState()
    val channelState by viewModel.channel.collectAsState()
    val commentsState by viewModel.comments.collectAsState()
    val subscriptionsFeed by viewModel.subscriptionsFeed.collectAsState()
    val subscribedUrls by viewModel.subscribedUrls.collectAsState()
    val history by viewModel.history.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val miniContent by viewModel.miniPlayer.collectAsState()
    val homeRefreshing by viewModel.homeRefreshing.collectAsState()
    val searchRefreshing by viewModel.searchRefreshing.collectAsState()
    val subscriptionsRefreshing by viewModel.subscriptionsRefreshing.collectAsState()
    val channelRefreshing by viewModel.channelRefreshing.collectAsState()

    val controller = rememberPlaybackController()
    var miniPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(controller, miniContent) {
        while (miniContent != null) {
            miniPlaying = controller?.isPlaying == true
            delay(500)
        }
    }

    var tab by remember { mutableStateOf(AppTab.Home) }
    var channelUrl by remember { mutableStateOf<String?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    val appContext = LocalContext.current
    val activity = remember(appContext) { appContext.findActivity() }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val watching = watchState !is WatchUiState.Idle
    val inChannel = channelUrl != null

    // Leaving the watch screen keeps the sound going in the mini player.
    fun leaveWatchScreen() {
        val playing = controller?.let {
            it.mediaItemCount > 0 && it.playbackState != Player.STATE_IDLE
        } == true
        if (playing) viewModel.minimizeVideo() else viewModel.closeVideo()
    }

    BackHandler(enabled = watching) { leaveWatchScreen() }
    BackHandler(enabled = !watching && settingsOpen) { settingsOpen = false }
    BackHandler(enabled = !watching && inChannel) {
        channelUrl = null
        viewModel.closeChannel()
    }
    BackHandler(enabled = !watching && searchOpen) {
        searchOpen = false
        query = ""
    }

    LaunchedEffect(tab) {
        when (tab) {
            AppTab.Shorts -> if (shortsItems.isEmpty()) viewModel.loadShorts()
            AppTab.Subscriptions -> viewModel.loadSubscriptionsFeed()
            AppTab.Library -> viewModel.refreshLibrary()
            else -> Unit
        }
    }

    if (settingsOpen) {
        val themeMode by viewModel.themeMode.collectAsState()
        val quality by viewModel.qualityPreference.collectAsState()
        val localePreference by viewModel.localePreference.collectAsState()
        val filter by viewModel.searchFilter.collectAsState()
        val sort by viewModel.searchSort.collectAsState()
        Column(modifier = Modifier.fillMaxSize().background(YtBackground)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { settingsOpen = false }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = com.kemo1111.kimotube.ui.theme.YtTextPrimary
                )
                androidx.compose.material3.Text(
                    text = "Back",
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    color = com.kemo1111.kimotube.ui.theme.YtTextPrimary,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            SettingsScreen(
                themeMode = themeMode,
                quality = quality,
                languageCountry = localePreference,
                contentFilter = filter,
                sort = sort,
                onTheme = { viewModel.setTheme(it) },
                onQuality = { viewModel.setDefaultQuality(it) },
                onLocale = { viewModel.setLocale(it) },
                onContentFilter = { viewModel.setSearchPreferences(it, sort) },
                onSort = { viewModel.setSearchPreferences(filter, it) },
                onClearCache = { viewModel.clearCache(appContext) }
            )
        }
        return
    }

    if (watching) {
        val content = watchState as? WatchUiState.Content
        WatchScreen(
            state = watchState,
            subscribed = content?.details?.channelUrl?.let { subscribedUrls.contains(it) } ?: false,
            comments = commentsState,
            onBack = { leaveWatchScreen() },
            onVideoClick = { viewModel.openVideo(it) },
            onRetry = { viewModel.retryVideo() },
            onSelectQuality = { viewModel.selectQuality(it) },
            onSubscribe = {
                content?.details?.let { details ->
                    viewModel.toggleSubscriptionFromVideo(
                        url = details.channelUrl,
                        name = details.channelName,
                        avatarUrl = details.channelAvatarUrl
                    )
                }
            },
            onOpenChannel = {
                val url = content?.details?.channelUrl
                if (!url.isNullOrBlank()) {
                    leaveWatchScreen()
                    channelUrl = url
                    viewModel.openChannel(url)
                }
            },
            onLoadComments = { url -> viewModel.loadComments(url) },
            onLoadMoreComments = { viewModel.loadMoreComments() },
            playlists = playlists,
            onDownload = {
                content?.details?.let { details -> viewModel.downloadVideo(appContext, details) }
            },
            onAddToPlaylist = { playlistId ->
                content?.details?.let { details -> viewModel.addToPlaylist(playlistId, details) }
            },
            onCreatePlaylist = { name ->
                content?.details?.let { details -> viewModel.createPlaylistWith(name, details) }
            },
            controller = controller,
            onEnterPip = { activity?.enterPlayerPip() },
            onShare = {
                val details = content?.details
                if (details != null) {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, details.url)
                        putExtra(android.content.Intent.EXTRA_SUBJECT, details.title)
                    }
                    appContext.startActivity(
                        android.content.Intent.createChooser(send, "Share video")
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        )
        return
    }

    if (inChannel) {
        val current = channelUrl
        Column(modifier = Modifier.fillMaxSize().background(YtBackground)) {
            Box(modifier = Modifier.weight(1f)) {
                ChannelScreen(
                    state = channelState,
                    subscribed = (channelState as? ChannelUiState.Content)
                        ?.header?.url?.let { subscribedUrls.contains(it) } ?: false,
                    refreshing = channelRefreshing,
                    onRefresh = { viewModel.refreshChannel() },
                    onBack = {
                        channelUrl = null
                        viewModel.closeChannel()
                    },
                    onSubscribe = { header -> viewModel.toggleSubscription(header) },
                    onVideoClick = { viewModel.openVideo(it) },
                    onRetry = { current?.let { viewModel.openChannel(it) } },
                    onLoadMore = { viewModel.loadMoreChannel() }
                )
            }
            miniContent?.let { content ->
                MiniPlayerBar(
                    title = content.details.title,
                    channelName = content.details.channelName,
                    thumbnailUrl = content.details.channelAvatarUrl,
                    playing = miniPlaying,
                    onExpand = { viewModel.restoreMiniPlayer() },
                    onTogglePlay = {
                        controller?.let { player -> player.playWhenReady = !player.isPlaying }
                        miniPlaying = controller?.isPlaying == true
                    },
                    onClose = {
                        controller?.stop()
                        controller?.clearMediaItems()
                        viewModel.closeMiniPlayer()
                    },
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }
        return
    }

    Scaffold(
        containerColor = YtBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (tab != AppTab.Shorts) {
                KimoTubeTopBar(
                    searching = searchOpen,
                    query = query,
                    onQueryChange = { query = it },
                    onSubmit = { viewModel.search(query) },
                    onOpenSearch = { searchOpen = true },
                    onCloseSearch = {
                        searchOpen = false
                        query = ""
                    },
                    onOpenSettings = { settingsOpen = true }
                )
            }
        },
        bottomBar = {
            Column {
                miniContent?.let { content ->
                    MiniPlayerBar(
                        title = content.details.title,
                        channelName = content.details.channelName,
                        thumbnailUrl = content.details.channelAvatarUrl,
                        playing = miniPlaying,
                        onExpand = { viewModel.restoreMiniPlayer() },
                        onTogglePlay = {
                            controller?.let { player -> player.playWhenReady = !player.isPlaying }
                            miniPlaying = controller?.isPlaying == true
                        },
                        onClose = {
                            controller?.stop()
                            controller?.clearMediaItems()
                            viewModel.closeMiniPlayer()
                        }
                    )
                }
                KimoTubeBottomBar(selected = tab, onSelect = { tab = it })
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(YtBackground)
        ) {
            Crossfade(
                targetState = if (searchOpen) "search" else tab.name,
                animationSpec = tween(durationMillis = 160),
                label = "content"
            ) { current ->
            if (current == "search") {
                SearchScreen(
                    state = searchState,
                    hasQuery = query.isNotBlank(),
                    refreshing = searchRefreshing,
                    onRefresh = { viewModel.refreshSearch() },
                    onVideoClick = { viewModel.openVideo(it) },
                    onRetry = { viewModel.search(query) },
                    onLoadMore = { viewModel.loadMore() }
                )
            } else {
                when (tab) {
                    AppTab.Home -> HomeScreen(
                        state = homeState,
                        refreshing = homeRefreshing,
                        onRefresh = { viewModel.refreshHome() },
                        onVideoClick = { viewModel.openVideo(it) },
                        onRetry = { viewModel.loadHome() },
                        onLoadMore = { viewModel.loadMore() },
                        onCategoryClick = { label ->
                            if (label == "All") {
                                viewModel.loadHome()
                            } else {
                                query = label
                                searchOpen = true
                                viewModel.search(label)
                            }
                        }
                    )
                    AppTab.Shorts -> ShortsScreen(
                        items = shortsItems,
                        details = shortsDetails,
                        loading = shortsLoading,
                        error = shortsError,
                        onNeedDetails = { viewModel.openShort(it) },
                        onRetry = { viewModel.loadShorts() }
                    )
                    AppTab.Library -> LibraryScreen(
                        history = history,
                        playlists = playlists,
                        downloads = downloads,
                        onPlayVideo = { viewModel.openVideo(it) },
                        onPlayDownload = { entry -> viewModel.playDownload(entry) },
                        onRemoveDownload = { entry -> viewModel.removeDownload(entry) },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                        onClearHistory = { viewModel.clearHistory() }
                    )
                    AppTab.Subscriptions -> SubscriptionsScreen(
                        state = subscriptionsFeed,
                        subscriptionCount = subscribedUrls.size,
                        refreshing = subscriptionsRefreshing,
                        onRefresh = { viewModel.refreshSubscriptionsFeed() },
                        onVideoClick = { viewModel.openVideo(it) },
                        onRetry = { viewModel.loadSubscriptionsFeed() }
                    )
                }
            }
            }
        }
    }
}
