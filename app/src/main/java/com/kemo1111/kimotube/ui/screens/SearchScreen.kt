package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kemo1111.kimotube.ui.FeedUiState
import com.kemo1111.kimotube.ui.components.EmptyState
import com.kemo1111.kimotube.ui.components.ErrorBox
import com.kemo1111.kimotube.ui.components.FeedSkeleton
import com.kemo1111.kimotube.ui.components.LoadingBox
import com.kemo1111.kimotube.ui.components.VideoRowItem
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: FeedUiState,
    hasQuery: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { if (hasQuery) onRefresh() },
        state = pullState,
        modifier = Modifier
            .fillMaxSize()
            .background(YtBackground),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = YtSurfaceElevated,
                color = YtRed
            )
        }
    ) {
        when {
            !hasQuery -> Hint("Search for anything on YouTube.")
            state is FeedUiState.Loading -> FeedSkeleton(rows = 6, compact = true)
            state is FeedUiState.Error -> ErrorBox(message = state.message, onRetry = onRetry)
            state is FeedUiState.Content -> {
                if (state.items.isEmpty()) {
                    EmptyState(
                        title = "No results",
                        message = "Nothing matched that search. Try different words.",
                        actionLabel = "Search again",
                        onAction = onRefresh
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(state.items, key = { it.url }) { card ->
                            VideoRowItem(card = card, onClick = { onVideoClick(card.url) })
                        }
                        if (state.hasMore) {
                            item {
                                LaunchedEffect(state.items.size) { onLoadMore() }
                                LoadingBox()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = YtTextSecondary
        )
    }
}
