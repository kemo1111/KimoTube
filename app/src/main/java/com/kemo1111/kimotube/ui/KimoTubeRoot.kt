package com.kemo1111.kimotube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kemo1111.kimotube.ui.components.KimoTubeBottomBar
import com.kemo1111.kimotube.ui.components.KimoTubeTopBar
import com.kemo1111.kimotube.ui.screens.HomeScreen
import com.kemo1111.kimotube.ui.screens.PlaceholderScreen
import com.kemo1111.kimotube.ui.screens.SearchScreen
import com.kemo1111.kimotube.ui.screens.ShortsScreen
import com.kemo1111.kimotube.ui.screens.WatchScreen
import com.kemo1111.kimotube.ui.theme.YtBackground

@Composable
fun KimoTubeRoot(viewModel: MainViewModel = viewModel()) {
    val homeState by viewModel.home.collectAsState()
    val searchState by viewModel.search.collectAsState()
    val watchState by viewModel.watch.collectAsState()
    val shortsItems by viewModel.shorts.collectAsState()
    val shortsDetails by viewModel.shortDetails.collectAsState()
    val shortsLoading by viewModel.shortsLoading.collectAsState()
    val shortsError by viewModel.shortsError.collectAsState()

    var tab by remember { mutableStateOf(AppTab.Home) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val watching = watchState !is WatchUiState.Idle

    BackHandler(enabled = watching) { viewModel.closeVideo() }
    BackHandler(enabled = !watching && searchOpen) {
        searchOpen = false
        query = ""
    }

    LaunchedEffect(tab) {
        if (tab == AppTab.Shorts && shortsItems.isEmpty()) viewModel.loadShorts()
    }

    if (watching) {
        WatchScreen(
            state = watchState,
            onBack = { viewModel.closeVideo() },
            onVideoClick = { viewModel.openVideo(it) },
            onRetry = { viewModel.retryVideo() },
            onSelectQuality = { viewModel.selectQuality(it) }
        )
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
                    }
                )
            }
        },
        bottomBar = {
            KimoTubeBottomBar(selected = tab, onSelect = { tab = it })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(YtBackground)
        ) {
            if (searchOpen) {
                SearchScreen(
                    state = searchState,
                    hasQuery = query.isNotBlank(),
                    onVideoClick = { viewModel.openVideo(it) },
                    onRetry = { viewModel.search(query) },
                    onLoadMore = { viewModel.loadMore() }
                )
            } else {
                when (tab) {
                    AppTab.Home -> HomeScreen(
                        state = homeState,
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
                    AppTab.Subscriptions -> PlaceholderScreen(
                        title = "Subscriptions",
                        message = "Signing in to follow channels is not wired up yet. For now the home feed, search and shorts are yours."
                    )
                }
            }
        }
    }
}
