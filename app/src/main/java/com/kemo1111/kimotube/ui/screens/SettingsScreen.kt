package com.kemo1111.kimotube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kemo1111.kimotube.ui.theme.YtBackground
import com.kemo1111.kimotube.ui.theme.YtDivider
import com.kemo1111.kimotube.ui.theme.YtSurfaceElevated
import com.kemo1111.kimotube.ui.theme.YtTextPrimary
import com.kemo1111.kimotube.ui.theme.YtTextSecondary

private data class Choice(val id: String, val label: String)

private val THEMES = listOf(Choice("dark", "Dark"), Choice("light", "Light"), Choice("system", "System"))

private val QUALITIES = listOf(
    Choice("auto", "Auto"),
    Choice("v1080", "1080p"),
    Choice("v720", "720p"),
    Choice("v480", "480p"),
    Choice("v360", "360p"),
    Choice("audio", "Audio only"),
)

private val LOCALES = listOf(
    Choice("", "Device default"),
    Choice("en|US", "English (US)"),
    Choice("en|GB", "English (UK)"),
    Choice("ar|EG", "Arabic (Egypt)"),
    Choice("fr|FR", "French"),
    Choice("de|DE", "German"),
    Choice("es|ES", "Spanish"),
    Choice("hi|IN", "Hindi"),
    Choice("pt|BR", "Portuguese (BR)"),
    Choice("tr|TR", "Turkish"),
)

private val CONTENT_FILTERS = listOf(
    Choice("all", "Everything"),
    Choice("videos", "Videos"),
    Choice("channels", "Channels"),
    Choice("playlists", "Playlists"),
)

private val SORTS = listOf(
    Choice("relevance", "Relevance"),
    Choice("upload_date", "Newest"),
    Choice("view_count", "View count"),
)

@Composable
fun SettingsScreen(
    themeMode: String,
    quality: String,
    languageCountry: String,
    contentFilter: String,
    sort: String,
    onTheme: (String) -> Unit,
    onQuality: (String) -> Unit,
    onLocale: (String) -> Unit,
    onContentFilter: (String) -> Unit,
    onSort: (String) -> Unit,
    onClearCache: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(YtBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = YtTextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
            )
        }
        item { Section("Theme", THEMES, themeMode, onTheme); Divider() }
        item { Section("Default quality", QUALITIES, quality, onQuality); Divider() }
        item { Section("Content language and country", LOCALES, languageCountry, onLocale); Divider() }
        item { Section("Search shows", CONTENT_FILTERS, contentFilter, onContentFilter); Divider() }
        item { Section("Search order", SORTS, sort, onSort); Divider() }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    text = "Clear cache",
                    style = MaterialTheme.typography.titleMedium,
                    color = YtTextPrimary
                )
                Text(
                    text = "Removes cached thumbnails and temporary files. History, playlists and downloads are kept.",
                    style = MaterialTheme.typography.bodySmall,
                    color = YtTextSecondary,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                Surface(
                    color = YtSurfaceElevated,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable { onClearCache() }
                ) {
                    Text(
                        text = "Clear cache",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = YtTextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    choices: List<Choice>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = YtTextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(choices) { choice ->
                val isSelected = choice.id == selected
                Surface(
                    color = if (isSelected) YtTextPrimary else YtSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onSelect(choice.id) }
                ) {
                    Text(
                        text = choice.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) YtBackground else YtTextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(thickness = 0.5.dp, color = YtDivider)
}
