package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.FoundationViewModel
import com.example.ui.Part1FoundationScreen
import com.example.ui.theme.NewTubeTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      NewTubeTheme {
        val foundationViewModel: FoundationViewModel = viewModel()
        val uiState by foundationViewModel.uiState.collectAsStateWithLifecycle()
        Part1FoundationScreen(
          state = uiState,
          onRunChecks = foundationViewModel::runSelfChecks,
          onSimulateDoubleTap = foundationViewModel::onSimulateDoubleTap,
          onResetDoubleTap = foundationViewModel::onResetDoubleTap,
          onSelectMaxHeight = foundationViewModel::onSelectMaxHeight,
        )
      }
    }
  }
}
