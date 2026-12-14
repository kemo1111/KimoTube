package com.kemo1111.kimotube.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kemo1111.kimotube.R
import com.kemo1111.kimotube.data.Comment
import com.kemo1111.kimotube.data.Playlist
import com.kemo1111.kimotube.data.VideoDetails
import com.kemo1111.kimotube.ui.CommentsUiState
import com.kemo1111.kimotube.ui.WatchUiState
import com.kemo1111.kimotube.ui.components.ChannelAvatar
import com.kemo1111.kimotube.ui.components.ErrorBox
import com.kemo1111.kimotube.ui.components.LoadingBox
import com.kemo1111.kimotube.ui.components.AddToPlaylistSheet
import com.kemo1111.kimotube.ui.components.QualitySheet
import com.kemo1111.kimotube.ui.components.SessionVideoPlayer
import com.kemo1111.kimotube.ui.components.VideoRowItem
import com.kemo1111.kimotube.ui.findActivity
import com.kemo1111.kimotube.ui.setPlayerFullscreen
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtDivider
import com.kemo1111.kimotube.ui.theme.YtRed
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchScreen(
    state: WatchUiState,
    subscribed: Boolean,
    comments: CommentsUiState,
    onBack: () -> Unit,
    onVideoClick: (String) -> Unit,
    onRetry: () -> Unit,
    onSelectQuality: (String) -> Unit,
    onSubscribe: () -> Unit,
    onOpenChannel: () -> Unit,
    onLoadComments: (String) -> Unit,
    onLoadMoreComments: () -> Unit,
    playlists: List<Playlist>,
    onDownload: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onEnterPip: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var fullscreen by remember { mutableStateOf(false) }
    var qualitySheetOpen by remember { mutableStateOf(false) }
    var playlistSheetOpen by remember { mutableStateOf(false) }

    val content = state as? WatchUiState.Content
    val option = content?.selectedOption

    LaunchedEffect(content?.details?.url) {
        content?.details?.url?.let(onLoadComments)
    }

    DisposableEffect(fullscreen) {
        activity?.setPlayerFullscreen(fullscreen)
        onDispose { activity?.setPlayerFullscreen(false) }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }

    if (fullscreen && content != null && option != null) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            SessionVideoPlayer(
                option = option,
                title = content.details.title,
                startPositionMs = 0L,
                zoomable = true,
                fillScreen = true,
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = { fullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fullscreen_exit),
                    contentDescription = "Exit fullscreen",
                    tint = Color.White
                )
            }
            Surface(
                color = Color(0x99000000),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clickable { qualitySheetOpen = true }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
        if (qualitySheetOpen) {
            QualitySheet(
                options = content.details.options,
                selectedId = content.selectedOptionId,
                onSelect = {
                    onSelectQuality(it)
                    qualitySheetOpen = false
                },
                onDismiss = { qualitySheetOpen = false }
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(YtBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                when (state) {
                    is WatchUiState.Content -> if (option != null) {
                        SessionVideoPlayer(
                            option = option,
                            title = state.details.title,
                            startPositionMs = 0L,
                            zoomable = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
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

                if (state is WatchUiState.Content && option != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0x99000000),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.clickable { qualitySheetOpen = true }
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = { fullscreen = true },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000))
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fullscreen),
                                contentDescription = "Fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        when (state) {
            is WatchUiState.Content -> {
                item {
                    VideoInfoBlock(
                        details = state.details,
                        qualityLabel = option?.label,
                        subscribed = subscribed,
                        onSubscribe = onSubscribe,
                        onOpenChannel = onOpenChannel,
                        onDownload = onDownload,
                        onOpenPlaylists = { playlistSheetOpen = true },
                        onEnterPip = onEnterPip,
                        onShare = onShare
                    )
                }
                item {
                    CommentsSection(
                        state = comments,
                        onRetry = { onLoadComments(state.details.url) },
                        onLoadMore = onLoadMoreComments
                    )
                }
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

    if (playlistSheetOpen && content != null) {
        AddToPlaylistSheet(
            playlists = playlists,
            onPick = {
                onAddToPlaylist(it)
                playlistSheetOpen = false
            },
            onCreate = {
                onCreatePlaylist(it)
                playlistSheetOpen = false
            },
            onDismiss = { playlistSheetOpen = false }
        )
    }

    if (qualitySheetOpen && content != null) {
        QualitySheet(
            options = content.details.options,
            selectedId = content.selectedOptionId,
            onSelect = {
                onSelectQuality(it)
                qualitySheetOpen = false
            },
            onDismiss = { qualitySheetOpen = false }
        )
    }
}

@Composable
private fun VideoInfoBlock(
    details: VideoDetails,
    qualityLabel: String?,
    subscribed: Boolean,
    onSubscribe: () -> Unit,
    onOpenChannel: () -> Unit,
    onDownload: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onEnterPip: () -> Unit,
    onShare: () -> Unit,
) {
    var descriptionExpanded by remember { mutableStateOf(false) }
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenChannel() }
            ) {
                ChannelAvatar(url = details.channelAvatarUrl, name = details.channelName, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column {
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
            }
            Surface(
                color = if (subscribed) YtSurfaceElevated else YtRed,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.clickable { onSubscribe() }
            ) {
                Text(
                    text = if (subscribed) "Subscribed" else "Subscribe",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        ActionRow(
            likesText = details.likesText,
            qualityLabel = qualityLabel,
            onDownload = onDownload,
            onOpenPlaylists = onOpenPlaylists,
            onEnterPip = onEnterPip,
            onShare = onShare
        )
        if (details.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = YtSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.clickable { descriptionExpanded = !descriptionExpanded }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = details.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextPrimary,
                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (descriptionExpanded) "Show less" else "Show more",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = YtTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentsSection(
    state: CommentsUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Text(
            text = "Comments",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = YtTextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        when (state) {
            is CommentsUiState.Loading -> LoadingBox()
            is CommentsUiState.Error -> Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = YtTextSecondary,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            is CommentsUiState.Content -> {
                if (state.disabled) {
                    Text(
                        text = "Comments are turned off for this video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else if (state.comments.isEmpty()) {
                    Text(
                        text = "No comments yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    state.comments.forEach { comment -> CommentRow(comment) }
                    if (state.hasMore) {
                        Text(
                            text = if (state.loadingMore) "Loading more comments..." else "Load more comments",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = YtTextSecondary,
                            modifier = Modifier
                                .padding(vertical = 10.dp)
                                .clickable { onLoadMore() }
                        )
                    }
                }
            }
            CommentsUiState.Idle -> Text(
                text = "Tap Retry if comments do not appear.",
                style = MaterialTheme.typography.bodySmall,
                color = YtTextSecondary,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .clickable { onRetry() }
            )
        }
    }
}

@Composable
private fun CommentRow(comment: Comment) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        ChannelAvatar(url = comment.avatarUrl, name = comment.author, size = 30.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = listOf(comment.author, comment.age)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = YtTextSecondary
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall,
                color = YtTextPrimary
            )
            comment.likes?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$it likes",
                    style = MaterialTheme.typography.labelSmall,
                    color = YtTextSecondary
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    likesText: String?,
    qualityLabel: String?,
    onDownload: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onEnterPip: () -> Unit,
    onShare: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { ActionPill(Icons.Filled.ThumbUp, likesText ?: "Like") }
        item { ActionPill(Icons.Filled.Share, "Share", onShare) }
        item { ActionPill(Icons.Filled.Settings, qualityLabel ?: "Quality") }
        item { ActionPill(null, "Download", onDownload) }
        item { ActionPill(null, "Playlist", onOpenPlaylists) }
        item { ActionPill(null, "PiP", onEnterPip) }
    }
}

@Composable
private fun ActionPill(icon: ImageVector?, label: String, onClick: () -> Unit = {}) {
    Surface(
        color = YtSurfaceElevated,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = YtTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = YtTextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
