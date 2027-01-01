package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.liskovsoft.appupdatechecker2.AppUpdateChecker
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeMediaService
import io.github.aleixrodriala.newtube.services.downloads.OfflineDownloadManager
import io.github.aleixrodriala.newtube.services.playback.PlaybackManager
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NewTubeViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = GlobalPreferences.instance(application)
  private val mediaService = YouTubeMediaService.instance()
  private val tvPairingClient = TvRemotePairingClient()
  val playbackManager = PlaybackManager(application, mediaService)
  private val downloadManager = OfflineDownloadManager(application)

  private val _uiState = MutableStateFlow(
    NewTubeUiState(
      historyItems = WatchHistoryCodec.decode(prefs.getString(KEY_WATCH_HISTORY, "")),
      downloadsPath = StoragePathHelper.getDownloadsDirectory(application)?.absolutePath.orEmpty(),
      settings = PlayerSettings(
        hideShorts = prefs.getBoolean(KEY_HIDE_SHORTS, true),
        sponsorBlockEnabled = prefs.getBoolean(KEY_SPONSORBLOCK, true),
        deArrowEnabled = prefs.getBoolean(KEY_DEARROW, true),
        rydEnabled = prefs.getBoolean(KEY_RYD, true),
        maxQualityHeight = prefs.getInt(KEY_MAX_QUALITY, 1080),
      ),
    ),
  )
  val uiState: StateFlow<NewTubeUiState> = _uiState.asStateFlow()

  init {
    playbackManager.connect()
    applyPlaybackSettings(_uiState.value.settings)

    viewModelScope.launch {
      playbackManager.uiState.collect { pbState ->
        _uiState.update { it.copy(playback = pbState) }
      }
    }
    viewModelScope.launch {
      downloadManager.downloads.collect { items ->
        _uiState.update { it.copy(downloads = items) }
      }
    }
    refreshHomeFeed()
  }

  fun selectTab(tab: NewTubeTab) {
    _uiState.update { it.copy(currentTab = tab, showDiagnostics = false) }
    if (tab == NewTubeTab.SUBSCRIPTIONS && _uiState.value.account != null && _uiState.value.subsFeed is FeedState.Idle) {
      refreshSubscriptionsFeed()
    }
  }

  fun setShowDiagnostics(show: Boolean) {
    _uiState.update { it.copy(showDiagnostics = show) }
  }

  fun setSearchOpen(open: Boolean) {
    _uiState.update {
      it.copy(
        isSearchOpen = open,
        searchFeed = if (!open) FeedState.Idle else it.searchFeed,
      )
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun submitSearch() {
    val query = _uiState.value.searchQuery.trim()
    if (query.isEmpty()) return
    _uiState.update { it.copy(searchFeed = FeedState.Loading, isSearchOpen = true) }
    val hideShorts = _uiState.value.settings.hideShorts
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.search(query, hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(searchFeed = FeedState.Success(group.items)) },
          onFailure = { err ->
            state.copy(searchFeed = FeedState.Error(err.localizedMessage ?: "Search request failed"))
          },
        )
      }
    }
  }

  fun refreshHomeFeed() {
    _uiState.update { it.copy(homeFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.getHomeFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(homeFeed = FeedState.Success(group.items)) },
          onFailure = { err ->
            state.copy(homeFeed = FeedState.Error(err.localizedMessage ?: "Unable to load feed"))
          },
        )
      }
    }
  }

  fun refreshSubscriptionsFeed() {
    if (_uiState.value.account == null) return
    _uiState.update { it.copy(subsFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.getSubscriptionsFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(subsFeed = FeedState.Success(group.items)) },
          onFailure = { err ->
            state.copy(subsFeed = FeedState.Error(err.localizedMessage ?: "Unable to load subscriptions"))
          },
        )
      }
    }
  }

  fun openVideo(item: MediaItem, queue: List<MediaItem> = listOf(item)) {
    val updatedHistory = WatchHistoryCodec.record(_uiState.value.historyItems, item)
    prefs.putString(KEY_WATCH_HISTORY, WatchHistoryCodec.encode(updatedHistory))
    _uiState.update {
      it.copy(
        historyItems = updatedHistory,
        isPlayerExpanded = true,
        activeStreamUrl = null,
        activeDislikeData = null,
      )
    }
    playbackManager.playItem(item, streamUrl = null, queue = queue)

    viewModelScope.launch(Dispatchers.IO) {
      val formatInfo = runCatching { mediaService.mediaItemService.getFormatInfo(item.videoId) }.getOrNull()
      val streamUrl = formatInfo?.hlsManifestUrl?.takeIf { it.isNotBlank() }
        ?: formatInfo?.adaptiveUrls?.firstOrNull()
      if (!streamUrl.isNullOrBlank() && _uiState.value.playback.currentItem?.videoId == item.videoId) {
        _uiState.update { it.copy(activeStreamUrl = streamUrl) }
        viewModelScope.launch(Dispatchers.Main.immediate) {
          playbackManager.playItem(item, streamUrl = streamUrl, queue = queue)
        }
      }

      if (_uiState.value.settings.rydEnabled) {
        runCatching { mediaService.dislikeService.getDislikeData(item.videoId) }
          .onSuccess { dislikes ->
            _uiState.update { current ->
              if (current.playback.currentItem?.videoId == item.videoId) {
                current.copy(activeDislikeData = dislikes)
              } else {
                current
              }
            }
          }
      }
    }
  }

  fun setPlayerExpanded(expanded: Boolean) {
    _uiState.update { it.copy(isPlayerExpanded = expanded) }
  }

  fun closePlayer() {
    if (playbackManager.uiState.value.isPlaying) {
      playbackManager.togglePlayPause()
    }
    _uiState.update { it.copy(isPlayerExpanded = false, activeStreamUrl = null, activeDislikeData = null) }
  }

  fun enqueueOfflineDownload(audioOnly: Boolean) {
    val item = _uiState.value.playback.currentItem ?: return
    val streamUrl = _uiState.value.activeStreamUrl
    if (streamUrl.isNullOrBlank()) {
      postMessage("No direct stream URL available to download yet")
      return
    }
    val quality = if (audioOnly) "audio" else "${_uiState.value.settings.maxQualityHeight}p"
    downloadManager.enqueue(
      videoId = item.videoId,
      title = _uiState.value.playback.displayTitle,
      author = item.author,
      streamUrl = streamUrl,
      qualityLabel = quality,
      isAudioOnly = audioOnly,
    )
    postMessage("Saved to Downloads queue")
  }

  fun cancelDownload(videoId: String) = downloadManager.cancel(videoId)

  fun deleteDownload(videoId: String) = downloadManager.delete(videoId)

  fun clearHistory() {
    prefs.putString(KEY_WATCH_HISTORY, "")
    _uiState.update { it.copy(historyItems = emptyList()) }
  }

  fun toggleHideShorts(enabled: Boolean) {
    prefs.putBoolean(KEY_HIDE_SHORTS, enabled)
    _uiState.update { it.copy(settings = it.settings.copy(hideShorts = enabled)) }
  }

  fun toggleSponsorBlock(enabled: Boolean) {
    prefs.putBoolean(KEY_SPONSORBLOCK, enabled)
    playbackManager.setSponsorBlockEnabled(enabled)
    _uiState.update { it.copy(settings = it.settings.copy(sponsorBlockEnabled = enabled)) }
  }

  fun toggleDeArrow(enabled: Boolean) {
    prefs.putBoolean(KEY_DEARROW, enabled)
    playbackManager.setDeArrowEnabled(enabled)
    _uiState.update { it.copy(settings = it.settings.copy(deArrowEnabled = enabled)) }
  }

  fun toggleRyd(enabled: Boolean) {
    prefs.putBoolean(KEY_RYD, enabled)
    _uiState.update { it.copy(settings = it.settings.copy(rydEnabled = enabled)) }
  }

  fun setMaxQuality(height: Int) {
    prefs.putInt(KEY_MAX_QUALITY, height)
    playbackManager.setQualityHeight(height)
    _uiState.update { it.copy(settings = it.settings.copy(maxQualityHeight = height)) }
  }

  fun requestDeviceCode(clientId: String) {
    _uiState.update { it.copy(isAuthLoading = true, authMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.signInService.requestDeviceCode(clientId) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { response -> state.copy(isAuthLoading = false, deviceCode = response, authMessage = null) },
          onFailure = { err ->
            state.copy(isAuthLoading = false, authMessage = err.localizedMessage ?: "Device-code request failed")
          },
        )
      }
    }
  }

  fun signOut() {
    mediaService.signInService.signOut()
    _uiState.update { it.copy(account = null, deviceCode = null, subsFeed = FeedState.Idle) }
  }

  fun pairTv(code: String) {
    _uiState.update { it.copy(isTvPairingLoading = true, tvPairingMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { tvPairingClient.pairWithCode(code) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { device ->
            state.copy(
              isTvPairingLoading = false,
              pairedTvDevice = device,
              tvPairingMessage = "Paired with ${device.deviceName}",
            )
          },
          onFailure = { err ->
            state.copy(
              isTvPairingLoading = false,
              tvPairingMessage = err.localizedMessage ?: "TV pairing failed",
            )
          },
        )
      }
    }
  }

  fun checkForUpdates(currentCode: Int, currentName: String) {
    val checker = AppUpdateChecker(currentCode, currentName)
    val info = checker.evaluateRelease(currentCode, currentName, "", "")
    _uiState.update {
      it.copy(
        updateStatusMessage = if (info.isUpdateAvailable) {
          "Update available: ${info.versionName}"
        } else {
          "Version $currentName is up to date"
        },
      )
    }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  private fun postMessage(message: String) {
    _uiState.update { it.copy(snackbarMessage = message) }
  }

  private fun applyPlaybackSettings(settings: PlayerSettings) {
    playbackManager.setSponsorBlockEnabled(settings.sponsorBlockEnabled)
    playbackManager.setDeArrowEnabled(settings.deArrowEnabled)
    playbackManager.setQualityHeight(settings.maxQualityHeight)
  }

  override fun onCleared() {
    playbackManager.release()
    downloadManager.release()
    super.onCleared()
  }

  companion object {
    private const val KEY_WATCH_HISTORY = "watch_history_json"
    private const val KEY_HIDE_SHORTS = "hide_shorts"
    private const val KEY_SPONSORBLOCK = "sponsorblock_enabled"
    private const val KEY_DEARROW = "dearrow_enabled"
    private const val KEY_RYD = "ryd_enabled"
    private const val KEY_MAX_QUALITY = "max_quality_height"
  }
}
