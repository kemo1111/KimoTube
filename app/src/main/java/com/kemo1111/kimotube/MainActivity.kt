package com.kemo1111.kimotube

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.kemo1111.kimotube.ui.KimoTubeRoot
import com.kemo1111.kimotube.ui.theme.KimoTubeTheme
import com.kemo1111.kimotube.ui.theme.YtBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15 forces edge-to-edge at targetSdk 35; ask for it on older versions too
        // and keep light icons on our dark background.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val viewModel: com.kemo1111.kimotube.ui.MainViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            KimoTubeTheme(mode = themeMode) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize().background(YtBackground)
                ) {
                    KimoTubeRoot(viewModel)
                }
            }
        }
    }
}
