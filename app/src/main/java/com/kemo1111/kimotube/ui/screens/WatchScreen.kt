package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kemo1111.kimotube.data.VideoDetails
import com.kemo1111.kimotube.ui.WatchUiState
import com.kemo1111.kimotube.ui.components.ChannelAvatar
import com.kemo1111.kimotube.ui.components.ErrorBox
import com.kemo1111.kimotube.ui.components.LoadingBox
import com.kemo1111.kimotube.ui.components.VideoPlayer
import com.kemo1111.kimotube.ui.components.VideoRowItem
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtDivider
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

@Composable
fun WatchScreen(
    state: WatchUiState,
    onBack: () -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(YtBackground)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                when (state) {
                    is WatchUiState.Content -> PlayerSection(state.details)
                    is WatchUiState.Loading -> LoadingBox(modifier = Modifier.align(Alignment.Center))
                    is WatchUiState.Error -> Text(
                        text = state.message,
                        color = YtTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                    WatchUiState.Idle -> Unit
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
            is WatchUiState.Content -> {
                item { VideoInfoBlock(state.details) }
                if (state.related.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(YtDivider)
                        )
                    }
                    items(state.related, key = { it.url }) { card ->
                        VideoRowItem(card = card, onClick = { onVideoClick(card.url) })
                    }
                }
            }
            is WatchUiState.Error -> item { ErrorBox(message = state.message, onRetry = onRetry) }
            is WatchUiState.Loading -> item { LoadingBox() }
            WatchUiState.Idle -> Unit
        }
    }
}

@Composable
private fun PlayerSection(details: VideoDetails) {
    var sourceIndex by remember(details.url) { mutableIntStateOf(0) }
    val source = details.sources.getOrNull(sourceIndex)
    if (source == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No playable stream for this video.",
                color = YtTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    } else {
        VideoPlayer(
            source = source,
            onError = { if (sourceIndex < details.sources.lastIndex) sourceIndex += 1 },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun VideoInfoBlock(details: VideoDetails) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = details.title,
            style = MaterialTheme.typography.titleLarge,
            color = YtTextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = listOf(details.viewsText, details.ageText)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = YtTextSecondary
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChannelAvatar(url = details.channelAvatarUrl, name = details.channelName, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = details.channelName,
                    style = MaterialTheme.typography.titleMedium,
                    color = YtTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                details.subscribersText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary,
                        maxLines = 1
                    )
                }
            }
            Surface(color = YtRed, shape = RoundedCornerShape(20.dp)) {
                Text(
                    text = "Subscribe",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        ActionRow(likesText = details.likesText)
        if (details.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(color = YtSurfaceElevated, shape = RoundedCornerShape(12.dp)) {
                Text(
                    text = details.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = YtTextPrimary,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ActionRow(likesText: String?) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { ActionPill(Icons.Filled.ThumbUp, likesText ?: "Like") }
        item { ActionPill(Icons.Filled.Share, "Share") }
        item { ActionPill(Icons.Filled.Download, "Download") }
        item { ActionPill(Icons.Filled.BookmarkBorder, "Save") }
    }
}

@Composable
private fun ActionPill(icon: ImageVector, label: String) {
    Surface(
        color = YtSurfaceElevated,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.clickable { }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = YtTextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = YtTextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
