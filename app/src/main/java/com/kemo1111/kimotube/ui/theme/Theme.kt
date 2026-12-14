package com.kemo1111.kimotube.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KimoTubeColors = darkColorScheme(
    primary = YtRed,
    onPrimary = Color.White,
    secondary = YtTextSecondary,
    onSecondary = YtBackground,
    background = YtBackground,
    onBackground = YtTextPrimary,
    surface = YtBackground,
    onSurface = YtTextPrimary,
    surfaceVariant = YtSurface,
    onSurfaceVariant = YtTextSecondary,
    outline = YtDivider,
    error = YtRed
)

@Composable
fun KimoTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KimoTubeColors,
        typography = KimoTubeTypography,
        content = content
    )
}
