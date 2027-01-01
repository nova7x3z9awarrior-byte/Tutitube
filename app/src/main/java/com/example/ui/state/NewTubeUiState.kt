package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.PlayabilityStatus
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

enum class AccountLibraryFilter {
  SUBSCRIPTIONS,
  WATCH_LATER,
  PLAYLISTS,
}

@Immutable
sealed interface FeedState {
  data object Idle : FeedState
  data object Loading : FeedState
  data class Success(
    val items: List<MediaItem>,
    val nextPageKey: String? = null,
    val isLoadingMore: Boolean = false,
    val sourceLabel: String = "",
  ) : FeedState {
    val hasNextPage: Boolean get() = !nextPageKey.isNullOrBlank()
  }
  data class Error(
    val message: String,
    val kind: FeedErrorKind = FeedErrorKind.UNKNOWN,
    val httpStatusCode: Int = 0,
    val requiresReauth: Boolean = false,
  ) : FeedState
}

@Immutable
sealed interface AuthUiState {
  data object SignedOut : AuthUiState
  data object FetchingConfig : AuthUiState
  data class ConfigurationError(val message: String) : AuthUiState
  data object MissingConfiguration : AuthUiState
  data object RequestingDeviceCode : AuthUiState
  data class DeviceCodeReady(
    val userCode: String,
    val verificationUrl: String,
    val remainingSeconds: Int,
    val isWaiting: Boolean = true,
  ) : AuthUiState
  data class Authorized(val account: AccountInfo) : AuthUiState
  data class ReauthorizationRequired(
    val account: AccountInfo?,
    val reason: String,
  ) : AuthUiState
  data object CodeExpired : AuthUiState
  data class AccessDenied(val message: String) : AuthUiState
  data class Failed(val message: String) : AuthUiState
  data object SigningOut : AuthUiState
}

@Immutable
sealed interface StreamResolutionState {
  data object Idle : StreamResolutionState
  data object Resolving : StreamResolutionState
  data class Ready(
    val streamUrl: String,
    val clientUsed: String,
    val qualityLabel: String,
    val isAudioOnly: Boolean,
  ) : StreamResolutionState
  data class Unavailable(
    val kind: PlayabilityStatus.Kind,
    val reason: String,
  ) : StreamResolutionState
  data class CipherRequired(
    val cipherCount: Int,
    val hasNParam: Boolean,
    val clientUsed: String,
  ) : StreamResolutionState
  data class Error(val message: String) : StreamResolutionState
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
  val accountLibraryFilter: AccountLibraryFilter = AccountLibraryFilter.SUBSCRIPTIONS,
  val showDiagnostics: Boolean = false,
  val isSearchOpen: Boolean = false,
  val searchQuery: String = "",
  val homeFeed: FeedState = FeedState.Idle,
  val subsFeed: FeedState = FeedState.Idle,
  val watchLaterFeed: FeedState = FeedState.Idle,
  val playlistsFeed: FeedState = FeedState.Idle,
  val searchFeed: FeedState = FeedState.Idle,
  val historyItems: List<MediaItem> = emptyList(),
  val downloads: List<DownloadEntry> = emptyList(),
  val downloadsPath: String = "",
  val playback: PlaybackUiState = PlaybackUiState(),
  val activeStreamUrl: String? = null,
  val activeFormatInfo: MediaItemFormatInfo? = null,
  val streamState: StreamResolutionState = StreamResolutionState.Idle,
  val isAudioOnlyMode: Boolean = false,
  val activeDislikeData: DislikeData? = null,
  val isPlayerExpanded: Boolean = false,
  val settings: PlayerSettings = PlayerSettings(),
  val account: AccountInfo? = null,
  val authState: AuthUiState = AuthUiState.SignedOut,
  val homeNeedsReauth: Boolean = false,
  val homeReauthReason: String? = null,
  val pairedTvDevice: PairedTvDevice? = null,
  val tvPairingMessage: String? = null,
  val isTvPairingLoading: Boolean = false,
  val updateStatusMessage: String? = null,
  val snackbarMessage: String? = null,
)
