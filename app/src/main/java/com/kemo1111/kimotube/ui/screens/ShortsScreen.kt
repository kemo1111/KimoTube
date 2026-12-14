package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kemo1111.kimotube.data.VideoCard
import com.kemo1111.kimotube.data.VideoDetails
import com.kemo1111.kimotube.ui.components.ChannelAvatar
import com.kemo1111.kimotube.ui.components.ErrorBox
import com.kemo1111.kimotube.ui.components.LoadingBox
import com.kemo1111.kimotube.ui.components.VideoPlayer
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

@Composable
fun ShortsScreen(
    items: List<VideoCard>,
    details: Map<String, VideoDetails>,
    loading: Boolean,
    error: String?,
    onNeedDetails: (String) -> Unit,
    onRetry: () -> Unit,
) {
    if (items.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(message = error, onRetry = onRetry)
                else -> Text(
                    text = "No shorts came back. Pull Home to refresh and try again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = YtTextSecondary,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState { items.size }

    LaunchedEffect(pagerState.currentPage) {
        items.getOrNull(pagerState.currentPage)?.let { onNeedDetails(it.url) }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().background(Color.Black),
        beyondViewportPageCount = 0
    ) { page ->
        val card = items[page]
        val isActive = page == pagerState.currentPage
        ShortPage(
            card = card,
            details = if (isActive) details[card.url] else null,
            isActive = isActive,
        )
    }
}

@Composable
private fun ShortPage(card: VideoCard, details: VideoDetails?, isActive: Boolean) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val option = details?.options?.firstOrNull()
        if (isActive && option != null) {
            VideoPlayer(
                option = option,
                onError = { },
                fillScreen = true,
                controllerAutoHide = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = card.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .statusBarsPadding()
                .padding(end = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ShortAction(Icons.Filled.ThumbUp, card.viewsText.ifBlank { "Like" })
            ShortAction(Icons.Filled.Share, "Share")
            ShortAction(Icons.Filled.Star, "Save")
            ShortAction(Icons.Filled.MoreVert, "")
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 72.dp, bottom = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelAvatar(url = card.channelAvatarUrl, name = card.channelName, size = 30.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = card.channelName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(10.dp))
                Surface(color = YtRed, shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = "Subscribe",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = card.title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Shorts",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFDDDDDD)
            )
        }
    }
}

@Composable
private fun ShortAction(icon: ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { null },
            tint = Color.White,
            modifier = Modifier.size(30.dp)
        )
        if (label.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
