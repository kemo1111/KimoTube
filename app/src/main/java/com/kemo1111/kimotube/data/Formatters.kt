package com.kemo1111.kimotube.data

import java.util.Locale

fun formatCount(count: Long): String {
    if (count < 0) return ""
    return when {
        count < 1_000L -> count.toString()
        count < 1_000_000L -> trimZero(String.format(Locale.US, "%.1f", count / 1_000.0), "K")
        count < 1_000_000_000L -> trimZero(String.format(Locale.US, "%.1f", count / 1_000_000.0), "M")
        else -> trimZero(String.format(Locale.US, "%.1f", count / 1_000_000_000.0), "B")
    }
}

private fun trimZero(value: String, suffix: String): String {
    val cleaned = if (value.endsWith(".0")) value.dropLast(2) else value
    return cleaned + suffix
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    }
}

fun formatViews(count: Long): String = when {
    count < 0 -> ""
    count == 0L -> "No views"
    count == 1L -> "1 view"
    else -> "${formatCount(count)} views"
}
