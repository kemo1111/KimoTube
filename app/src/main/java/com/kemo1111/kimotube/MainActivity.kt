package com.kemo1111.kimotube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.kemo1111.kimotube.ui.KimoTubeRoot
import com.kemo1111.kimotube.ui.theme.KimoTubeTheme
import com.kemo1111.kimotube.ui.theme.YtBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KimoTubeTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize().background(YtBackground)
                ) {
                    KimoTubeRoot()
                }
            }
        }
    }
}
