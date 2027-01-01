package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.screens.NewTubeApp
import com.example.ui.theme.NewTubeTheme
import io.github.aleixrodriala.newtube.services.playback.PictureInPictureHelper

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      NewTubeTheme {
        NewTubeApp(
          onEnterPip = { PictureInPictureHelper.enterPip(this@MainActivity) },
        )
      }
    }
  }
}
