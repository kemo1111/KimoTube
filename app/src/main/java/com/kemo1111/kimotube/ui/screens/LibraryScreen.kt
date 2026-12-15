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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kemo1111.kimotube.ui.components.EmptyState
import com.kemo1111.kimotube.data.DownloadEntry
import com.kemo1111.kimotube.data.Playlist
import com.kemo1111.kimotube.data.StoredVideo
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

private enum class LibraryTab(val label: String) {
    History("History"),
    Playlists("Playlists"),
    Downloads("Downloads"),
}

@Composable
fun LibraryScreen(
    history: List<StoredVideo>,
    playlists: List<Playlist>,
    downloads: List<DownloadEntry>,
    onPlayVideo: (String) -> Unit,
    onPlayDownload: (DownloadEntry) -> Unit,
    onRemoveDownload: (DownloadEntry) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var tab by remember { mutableStateOf(LibraryTab.History) }

    Column(modifier = Modifier.fillMaxSize().background(YtBackground)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryTab.entries.toList()) { entry ->
                val selected = entry == tab
                Surface(
                    color = if (selected) YtTextPrimary else YtSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { tab = entry }
                ) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) YtBackground else YtTextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        when (tab) {
            LibraryTab.History -> {
                if (history.isEmpty()) {
                    EmptyState(
                        title = "No history yet",
                        message = "Videos you watch show up here."
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            RowActions("Clear history", onClearHistory)
                        }
                        items(history, key = { it.url }) { video ->
                            LibraryRow(
                                title = video.title,
                                subtitle = video.channelName,
                                thumbnailUrl = video.thumbnailUrl,
                                onClick = { onPlayVideo(video.url) },
                                actionLabel = null,
                                onAction = null,
                            )
                        }
                    }
                }
            }
            LibraryTab.Playlists -> {
                if (playlists.isEmpty()) {
                    EmptyState(
                        title = "No playlists yet",
                        message = "Save a video to a playlist from its watch screen."
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(playlists, key = { it.id }) { playlist ->
                            Column {
                                LibraryRow(
                                    title = playlist.name,
                                    subtitle = "${playlist.videos.size} videos",
                                    thumbnailUrl = playlist.videos.firstOrNull()?.thumbnailUrl,
                                    onClick = { playlist.videos.firstOrNull()?.let { onPlayVideo(it.url) } },
                                    actionLabel = "Delete",
                                    onAction = { onDeletePlaylist(playlist.id) },
                                )
                                playlist.videos.take(3).forEach { video ->
                                    LibraryRow(
                                        title = video.title,
                                        subtitle = video.channelName,
                                        thumbnailUrl = video.thumbnailUrl,
                                        onClick = { onPlayVideo(video.url) },
                                        actionLabel = null,
                                        onAction = null,
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.Downloads -> {
                if (downloads.isEmpty()) {
                    EmptyState(
                        title = "No downloads yet",
                        message = "Download a video from its watch screen to watch it offline."
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(downloads, key = { it.videoUrl }) { entry ->
                            LibraryRow(
                                title = entry.title,
                                subtitle = entry.channelName,
                                thumbnailUrl = entry.thumbnailUrl,
                                onClick = { onPlayDownload(entry) },
                                actionLabel = "Remove",
                                onAction = { onRemoveDownload(entry) },
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun RowActions(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = YtTextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (compact) 96.dp else 130.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(YtSurfaceElevated)
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = YtTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = YtTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = YtTextSecondary,
                modifier = Modifier
                    .clickable { onAction() }
                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
            )
        }
    }
}
