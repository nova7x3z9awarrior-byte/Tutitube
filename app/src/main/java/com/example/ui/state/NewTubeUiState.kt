package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.DeviceCodeResponse
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.aleixrodriala.newtube.services.downloads.DownloadEntry
import io.github.aleixrodriala.newtube.services.playback.PlaybackUiState
import io.github.aleixrodriala.newtube.services.remote.PairedTvDevice

enum class NewTubeTab {
  HOME,
  SUBSCRIPTIONS,
  HISTORY,
  DOWNLOADS,
  YOU,
}

@Immutable
sealed interface FeedState {
  data object Idle : FeedState
  data object Loading : FeedState
  data class Success(val items: List<MediaItem>) : FeedState
  data class Error(val message: String) : FeedState
}

@Immutable
data class PlayerSettings(
  val hideShorts: Boolean = true,
  val sponsorBlockEnabled: Boolean = true,
  val deArrowEnabled: Boolean = true,
  val rydEnabled: Boolean = true,
  val maxQualityHeight: Int = 1080,
)

@Immutable
data class NewTubeUiState(
  val currentTab: NewTubeTab = NewTubeTab.HOME,
  val showDiagnostics: Boolean = false,
  val isSearchOpen: Boolean = false,
  val searchQuery: String = "",
  val homeFeed: FeedState = FeedState.Idle,
  val subsFeed: FeedState = FeedState.Idle,
  val searchFeed: FeedState = FeedState.Idle,
  val historyItems: List<MediaItem> = emptyList(),
  val downloads: List<DownloadEntry> = emptyList(),
  val downloadsPath: String = "",
  val playback: PlaybackUiState = PlaybackUiState(),
  val activeStreamUrl: String? = null,
  val activeDislikeData: DislikeData? = null,
  val isPlayerExpanded: Boolean = false,
  val settings: PlayerSettings = PlayerSettings(),
  val account: AccountInfo? = null,
  val deviceCode: DeviceCodeResponse? = null,
  val authMessage: String? = null,
  val isAuthLoading: Boolean = false,
  val pairedTvDevice: PairedTvDevice? = null,
  val tvPairingMessage: String? = null,
  val isTvPairingLoading: Boolean = false,
  val updateStatusMessage: String? = null,
  val snackbarMessage: String? = null,
)
