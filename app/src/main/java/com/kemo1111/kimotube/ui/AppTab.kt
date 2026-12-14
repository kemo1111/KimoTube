package com.kemo1111.kimotube.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(
    val label: String,
    val icon: ImageVector,
) {
    Home("Home", Icons.Filled.Home),
    Shorts("Shorts", Icons.Filled.PlayArrow),
    Subscriptions("Subscriptions", Icons.Filled.List),
    Library("You", Icons.Filled.Person),
}
