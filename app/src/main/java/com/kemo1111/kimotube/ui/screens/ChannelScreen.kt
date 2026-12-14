package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kemo1111.kimotube.data.ChannelHeader
import com.kemo1111.kimotube.ui.ChannelUiState
import com.kemo1111.kimotube.ui.components.ChannelAvatar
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
fun ChannelScreen(
    state: ChannelUiState,
    subscribed: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onSubscribe: (ChannelHeader) -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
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
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(2.4f).background(YtSurfaceElevated)) {
                val header = (state as? ChannelUiState.Content)?.header
                if (header?.bannerUrl != null) {
                    AsyncImage(
                        model = header.bannerUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }
        }

        when (state) {
            is ChannelUiState.Loading -> item { FeedSkeleton(rows = 3) }
            is ChannelUiState.Error -> item { ErrorBox(message = state.message, onRetry = onRetry) }
            is ChannelUiState.Content -> {
                item { ChannelHeaderBlock(state.header, subscribed, onSubscribe) }
                if (state.videos.isEmpty()) {
                    item {
                        EmptyState(
                            title = "No videos yet",
                            message = "This channel has not posted a public video.",
                            actionLabel = "Refresh",
                            onAction = onRefresh
                        )
                    }
                }
                items(state.videos, key = { it.url }) { card ->
                    VideoCardItem(card = card, onClick = { onVideoClick(card.url) })
                }
                if (state.hasMore) {
                    item {
                        LaunchedEffect(state.videos.size) { onLoadMore() }
                        LoadingBox()
                    }
                }
            }
            ChannelUiState.Idle -> Unit
        }
    }
    }
}

@Composable
private fun ChannelHeaderBlock(
    header: ChannelHeader,
    subscribed: Boolean,
    onSubscribe: (ChannelHeader) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChannelAvatar(url = header.avatarUrl, name = header.name, size = 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = header.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = YtTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                header.subscriberText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (header.description.isNotBlank()) {
            Text(
                text = header.description,
                style = MaterialTheme.typography.bodySmall,
                color = YtTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
        }
        Surface(
            color = if (subscribed) YtSurfaceElevated else YtRed,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.clickable { onSubscribe(header) }
        ) {
            Text(
                text = if (subscribed) "Subscribed" else "Subscribe",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Videos",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = YtTextPrimary,
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}
