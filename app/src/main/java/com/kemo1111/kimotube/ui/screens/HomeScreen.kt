package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

private val CATEGORIES = listOf(
    "All",
    "Music",
    "Gaming",
    "News",
    "Podcasts",
    "Live",
    "Movies",
    "Sports",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: FeedUiState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onCategoryClick: (String) -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(YtBackground)
        ) {
            item { CategoryChips(onCategoryClick) }
            when (state) {
                is FeedUiState.Loading -> item { FeedSkeleton(rows = 4) }
                is FeedUiState.Error -> item { ErrorBox(message = state.message, onRetry = onRetry) }
                is FeedUiState.Content -> {
                    if (state.items.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Nothing to show yet",
                                message = "YouTube came back with an empty feed. Pull down to try again.",
                                actionLabel = "Refresh",
                                onAction = onRefresh
                            )
                        }
                    }
                    items(state.items, key = { it.url }) { card ->
                        VideoCardItem(card = card, onClick = { onVideoClick(card.url) })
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

@Composable
private fun CategoryChips(onCategoryClick: (String) -> Unit) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(CATEGORIES) { label ->
            val isFirst = label == CATEGORIES.first()
            Surface(
                color = if (isFirst) YtTextPrimary else YtSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { onCategoryClick(label) }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (isFirst) YtBackground else YtTextPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
