package com.kemo1111.kimotube.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KimoTubeLightColors = lightColorScheme(
    primary = YtRed,
    onPrimary = Color.White,
    secondary = Color(0xFF606060),
    onSecondary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0F0F0F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F0F0F),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF606060),
    outline = Color(0xFFD9D9D9),
    error = YtRed
)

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
fun KimoTubeTheme(
    mode: String = com.kemo1111.kimotube.data.Settings.THEME_DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (mode) {
        com.kemo1111.kimotube.data.Settings.THEME_LIGHT -> false
        com.kemo1111.kimotube.data.Settings.THEME_SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (useDark) KimoTubeColors else KimoTubeLightColors,
        typography = KimoTubeTypography,
        content = content
    )
}
