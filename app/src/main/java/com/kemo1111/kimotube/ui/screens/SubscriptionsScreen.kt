package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kemo1111.kimotube.ui.FeedUiState
import com.kemo1111.kimotube.ui.components.EmptyState
import com.kemo1111.kimotube.ui.components.ErrorBox
import com.kemo1111.kimotube.ui.components.FeedSkeleton
import com.kemo1111.kimotube.ui.components.LoadingBox
import com.kemo1111.kimotube.ui.components.VideoCardItem
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    state: FeedUiState,
    subscriptionCount: Int,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { if (subscriptionCount > 0) onRefresh() },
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
        if (subscriptionCount == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(YtBackground)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No subscriptions yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = YtTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Open a video or a channel and tap Subscribe. Their newest uploads show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = YtTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            return@PullToRefreshBox
        }

        LazyColumn(modifier = Modifier.fillMaxSize().background(YtBackground)) {
            item {
                Text(
                    text = "Latest from your channels",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = YtTextPrimary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
            when (state) {
                is FeedUiState.Loading -> item { FeedSkeleton(rows = 4) }
                is FeedUiState.Error -> item { ErrorBox(message = state.message, onRetry = onRetry) }
                is FeedUiState.Content -> {
                    items(state.items, key = { it.url }) { card ->
                        VideoCardItem(card = card, onClick = { onVideoClick(card.url) })
                    }
                    if (state.items.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Nothing new",
                                message = "Your channels have not posted anything new yet.",
                                actionLabel = "Refresh",
                                onAction = onRefresh
                            )
                        }
                    }
                }
            }
        }
    }
}
