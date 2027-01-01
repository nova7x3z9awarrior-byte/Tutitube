package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appupdatechecker.UpdateCheckHelper
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.liskovsoft.mediaserviceinterfaces.SignInService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeMediaItemService
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.aleixrodriala.newtube.services.downloads.OfflineDownloadManager
import io.github.aleixrodriala.newtube.services.playback.PlaybackManager
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NewTubeViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = GlobalPreferences.instance(application)
  private val serviceManager = YouTubeServiceManager.instance()
  private val tvPairingClient = TvRemotePairingClient()
  val playbackManager = PlaybackManager(application, serviceManager)
  private val downloadManager = OfflineDownloadManager(application)

  private var homeJob: Job? = null
  private var homeMoreJob: Job? = null
  private var subsJob: Job? = null
  private var subsMoreJob: Job? = null
  private var watchLaterJob: Job? = null
  private var playlistsJob: Job? = null
  private var searchJob: Job? = null
  private var videoDetailJob: Job? = null
  private var signInDisposable: Disposable? = null

  private val accountChangeListener = SignInService.OnAccountChange { account ->
    applyAccountState(account)
  }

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
    YouTubeMediaItemService.setSingleFlightEnabled(true)
    YouTubeMediaItemService.setPreconnectMediaHost(true)

    serviceManager.signInService.addOnAccountChange(accountChangeListener)
    applyAccountState(serviceManager.signInService.selectedAccount, triggerHomeReload = false)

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

    refreshHomeFeed(allowConcurrentCancel = false)
  }

  private fun applyAccountState(account: Account?, triggerHomeReload: Boolean = true) {
    val active = account?.takeIf { !it.isEmpty }
    _uiState.update {
      it.copy(
        account = active,
        authState = if (active != null) AuthUiState.Authorized(active) else AuthUiState.SignedOut,
        homeNeedsReauth = false,
        homeReauthReason = null,
        subsFeed = if (active != null) it.subsFeed else FeedState.Idle,
        watchLaterFeed = if (active != null) it.watchLaterFeed else FeedState.Idle,
        playlistsFeed = if (active != null) it.playlistsFeed else FeedState.Idle,
      )
    }
    if (triggerHomeReload) {
      serviceManager.invalidateCache()
      refreshHomeFeed()
      if (_uiState.value.currentTab == NewTubeTab.SUBSCRIPTIONS && active != null) {
        refreshCurrentLibraryFeed()
      }
    }
  }

  fun selectTab(tab: NewTubeTab) {
    _uiState.update { it.copy(currentTab = tab, showDiagnostics = false) }
    if (tab == NewTubeTab.SUBSCRIPTIONS && _uiState.value.account != null) {
      loadActiveLibraryFilter()
    }
  }

  fun selectAccountLibraryFilter(filter: AccountLibraryFilter) {
    _uiState.update { it.copy(accountLibraryFilter = filter) }
    if (_uiState.value.account != null) {
      loadActiveLibraryFilter()
    }
  }

  private fun loadActiveLibraryFilter() {
    when (_uiState.value.accountLibraryFilter) {
      AccountLibraryFilter.SUBSCRIPTIONS -> if (_uiState.value.subsFeed is FeedState.Idle) refreshSubscriptionsFeed()
      AccountLibraryFilter.WATCH_LATER -> if (_uiState.value.watchLaterFeed is FeedState.Idle) refreshWatchLaterFeed()
      AccountLibraryFilter.PLAYLISTS -> if (_uiState.value.playlistsFeed is FeedState.Idle) refreshPlaylistsFeed()
    }
  }

  fun refreshCurrentLibraryFeed() {
    when (_uiState.value.accountLibraryFilter) {
      AccountLibraryFilter.SUBSCRIPTIONS -> refreshSubscriptionsFeed()
      AccountLibraryFilter.WATCH_LATER -> refreshWatchLaterFeed()
      AccountLibraryFilter.PLAYLISTS -> refreshPlaylistsFeed()
    }
  }

  fun setShowDiagnostics(show: Boolean) {
    _uiState.update { it.copy(showDiagnostics = show) }
  }

  fun setSearchOpen(open: Boolean) {
    if (!open) {
      searchJob?.cancel()
    }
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
    searchJob?.cancel()
    _uiState.update { it.copy(searchFeed = FeedState.Loading, isSearchOpen = true) }
    val hideShorts = _uiState.value.settings.hideShorts
    searchJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val groups = serviceManager.contentService.getSearch(query).orEmpty()
        mergeMediaGroups(groups, defaultTitle = "Search", hideShorts = hideShorts)
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { feed -> state.copy(searchFeed = feed) },
          onFailure = { err -> state.copy(searchFeed = err.toErrorState("Search request failed")) },
        )
      }
    }
  }

  fun refreshHomeFeed(allowConcurrentCancel: Boolean = true) {
    if (!allowConcurrentCancel && homeJob?.isActive == true) return
    homeJob?.cancel()
    homeMoreJob?.cancel()
    _uiState.update { it.copy(homeFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    homeJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val homeGroups = serviceManager.contentService.home.orEmpty()
        val homeItems = homeGroups.flatMap { it.mediaItems.orEmpty() }
        if (homeItems.isNotEmpty()) {
          mergeMediaGroups(homeGroups, defaultTitle = "Home", hideShorts = hideShorts)
        } else {
          val trendingGroups = runCatching {
            serviceManager.contentService.trendingObserve.blockingFirst()
          }.getOrDefault(emptyList())
          if (trendingGroups.isNotEmpty()) {
            mergeMediaGroups(trendingGroups, defaultTitle = "Trending", hideShorts = hideShorts)
          } else {
            mergeMediaGroups(homeGroups, defaultTitle = "Home", hideShorts = hideShorts)
          }
        }
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { feed -> state.copy(homeFeed = feed) },
          onFailure = { err ->
            val errState = err.toErrorState("Unable to load Home feed")
            if (errState.requiresReauth) {
              state.copy(
                homeFeed = errState,
                homeNeedsReauth = true,
                homeReauthReason = errState.message,
                authState = AuthUiState.ReauthorizationRequired(state.account, errState.message),
              )
            } else {
              state.copy(homeFeed = errState)
            }
          },
        )
      }
    }
  }

  fun loadAnonymousHomeFeed() {
    homeJob?.cancel()
    homeMoreJob?.cancel()
    _uiState.update { it.copy(homeFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    homeJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val trending = serviceManager.contentService.trendingObserve.blockingFirst()
        mergeMediaGroups(trending, defaultTitle = "Trending", hideShorts = hideShorts)
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { feed -> state.copy(homeFeed = feed) },
          onFailure = { err -> state.copy(homeFeed = err.toErrorState("Unable to load public Home feed")) },
        )
      }
    }
  }

  fun loadMoreHomeFeed() {
    val current = _uiState.value.homeFeed as? FeedState.Success ?: return
    val group = current.sourceGroup ?: return
    if (!current.hasNextPage || current.isLoadingMore || homeMoreJob?.isActive == true) return
    val hideShorts = _uiState.value.settings.hideShorts
    _uiState.update { state ->
      val feed = state.homeFeed as? FeedState.Success ?: return@update state
      state.copy(homeFeed = feed.copy(isLoadingMore = true))
    }
    homeMoreJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { serviceManager.contentService.continueGroup(group) }
      _uiState.update { state ->
        val feed = state.homeFeed as? FeedState.Success ?: return@update state
        result.fold(
          onSuccess = { page ->
            val nextItems = filterFeedItems(page?.mediaItems.orEmpty(), hideShorts)
            state.copy(
              homeFeed = feed.copy(
                items = mergeUnique(feed.items, nextItems),
                nextPageKey = page?.nextPageKey,
                isLoadingMore = false,
                sourceGroup = page ?: feed.sourceGroup,
              ),
            )
          },
          onFailure = {
            state.copy(homeFeed = feed.copy(isLoadingMore = false))
          },
        )
      }
    }
  }

  fun refreshSubscriptionsFeed() {
    if (_uiState.value.account == null) return
    subsJob?.cancel()
    subsMoreJob?.cancel()
    _uiState.update { it.copy(subsFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    subsJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { serviceManager.contentService.subscriptions }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(subsFeed = group.toSuccessState(hideShorts, "Subscriptions")) },
          onFailure = { err -> state.copy(subsFeed = err.toErrorState("Unable to load subscriptions")) },
        )
      }
    }
  }

  fun loadMoreSubscriptionsFeed() {
    val current = _uiState.value.subsFeed as? FeedState.Success ?: return
    val group = current.sourceGroup ?: return
    if (!current.hasNextPage || current.isLoadingMore || subsMoreJob?.isActive == true) return
    val hideShorts = _uiState.value.settings.hideShorts
    _uiState.update { state ->
      val feed = state.subsFeed as? FeedState.Success ?: return@update state
      state.copy(subsFeed = feed.copy(isLoadingMore = true))
    }
    subsMoreJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { serviceManager.contentService.continueGroup(group) }
      _uiState.update { state ->
        val feed = state.subsFeed as? FeedState.Success ?: return@update state
        result.fold(
          onSuccess = { page ->
            val nextItems = filterFeedItems(page?.mediaItems.orEmpty(), hideShorts)
            state.copy(
              subsFeed = feed.copy(
                items = mergeUnique(feed.items, nextItems),
                nextPageKey = page?.nextPageKey,
                isLoadingMore = false,
                sourceGroup = page ?: feed.sourceGroup,
              ),
            )
          },
          onFailure = {
            state.copy(subsFeed = feed.copy(isLoadingMore = false))
          },
        )
      }
    }
  }

  fun refreshWatchLaterFeed() {
    if (_uiState.value.account == null) return
    watchLaterJob?.cancel()
    _uiState.update { it.copy(watchLaterFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    watchLaterJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val rows = serviceManager.contentService.playlistRowsObserve.blockingFirst()
        val wl = rows.firstOrNull { group ->
          val t = group?.title.orEmpty()
          t.contains("watch later", ignoreCase = true)
        } ?: rows.firstOrNull()
        wl.toSuccessState(hideShorts, "Watch Later")
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { feed -> state.copy(watchLaterFeed = feed) },
          onFailure = { err -> state.copy(watchLaterFeed = err.toErrorState("Unable to load Watch Later")) },
        )
      }
    }
  }

  fun refreshPlaylistsFeed() {
    if (_uiState.value.account == null) return
    playlistsJob?.cancel()
    _uiState.update { it.copy(playlistsFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    playlistsJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val playlists = serviceManager.contentService.playlistsObserve.blockingFirst()
        playlists.toSuccessState(hideShorts, "Playlists")
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { feed -> state.copy(playlistsFeed = feed) },
          onFailure = { err -> state.copy(playlistsFeed = err.toErrorState("Unable to load Playlists")) },
        )
      }
    }
  }

  fun openVideo(item: MediaItem, queue: List<MediaItem> = listOf(item)) {
    val videoId = item.videoId?.takeIf { it.isNotBlank() } ?: return
    val updatedHistory = WatchHistoryCodec.record(_uiState.value.historyItems, item)
    prefs.putString(KEY_WATCH_HISTORY, WatchHistoryCodec.encode(updatedHistory))
    videoDetailJob?.cancel()
    _uiState.update {
      it.copy(
        historyItems = updatedHistory,
        isPlayerExpanded = true,
        activeStreamUrl = null,
        activeFormatInfo = null,
        streamState = StreamResolutionState.Resolving,
        isAudioOnlyMode = false,
        activeDislikeData = null,
      )
    }
    playbackManager.playItem(item, streamUrl = null, queue = queue, refreshEnhancements = true)

    videoDetailJob = viewModelScope.launch(Dispatchers.IO) {
      val formatResult = runCatching { serviceManager.mediaItemService.getFormatInfo(videoId) }
      if (_uiState.value.playback.currentItem?.videoId == videoId) {
        formatResult.fold(
          onSuccess = { formatInfo ->
            if (formatInfo == null) {
              _uiState.update { current ->
                if (current.playback.currentItem?.videoId == videoId) {
                  current.copy(
                    activeStreamUrl = null,
                    activeFormatInfo = null,
                    streamState = StreamResolutionState.Error("YouTube returned no stream info for this video"),
                  )
                } else {
                  current
                }
              }
            } else {
              applyResolvedFormatInfo(
                item = item,
                formatInfo = formatInfo,
                queue = queue,
                audioOnly = _uiState.value.isAudioOnlyMode,
                maxQuality = _uiState.value.settings.maxQualityHeight,
                startPositionMs = 0L,
              )
            }
          },
          onFailure = { err ->
            Log.e(TAG, "Stream resolution failed for $videoId: ${err.message}")
            _uiState.update { current ->
              if (current.playback.currentItem?.videoId == videoId) {
                current.copy(
                  activeStreamUrl = null,
                  activeFormatInfo = null,
                  streamState = StreamResolutionState.Error(
                    err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Failed to resolve playback stream",
                  ),
                )
              } else {
                current
              }
            }
          },
        )
      }

      if (_uiState.value.settings.rydEnabled) {
        runCatching { serviceManager.mediaItemService.getDislikeDataObserve(videoId).blockingFirst() }
          .onSuccess { dislikes ->
            _uiState.update { current ->
              if (current.playback.currentItem?.videoId == videoId) {
                current.copy(activeDislikeData = dislikes)
              } else {
                current
              }
            }
          }
      }
    }
  }

  private suspend fun applyResolvedFormatInfo(
    item: MediaItem,
    formatInfo: MediaItemFormatInfo,
    queue: List<MediaItem>,
    audioOnly: Boolean,
    maxQuality: Int,
    startPositionMs: Long,
  ) {
    val videoId = item.videoId ?: return
    val (playabilityKind, reason) = StreamSelector.classifyPlayability(formatInfo)
    if (playabilityKind != PlayabilityKind.OK) {
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == videoId) {
          current.copy(
            activeStreamUrl = null,
            activeFormatInfo = formatInfo,
            streamState = StreamResolutionState.Unavailable(playabilityKind, reason),
          )
        } else {
          current
        }
      }
      return
    }

    val selected = StreamSelector.selectBest(formatInfo, maxQuality, audioOnly)
    if (selected != null) {
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == videoId) {
          current.copy(
            activeStreamUrl = selected.url,
            activeFormatInfo = formatInfo,
            isAudioOnlyMode = audioOnly,
            streamState = StreamResolutionState.Ready(
              streamUrl = selected.url,
              clientUsed = selected.clientUsed,
              qualityLabel = selected.qualityLabel,
              isAudioOnly = selected.isAudioOnly,
            ),
          )
        } else {
          current
        }
      }
      if (_uiState.value.playback.currentItem?.videoId == videoId) {
        withContext(Dispatchers.Main.immediate) {
          playbackManager.playItem(
            item = item,
            streamUrl = selected.url,
            queue = queue,
            startPositionMs = startPositionMs,
            refreshEnhancements = false,
          )
        }
      }
    } else {
      val clientTag = formatInfo.clientInfo?.clientName?.takeIf { it.isNotBlank() } ?: "InnerTube"
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == videoId) {
          current.copy(
            activeStreamUrl = null,
            activeFormatInfo = formatInfo,
            streamState = StreamResolutionState.Error(
              "YouTube returned no playable streams for this video ($clientTag)",
            ),
          )
        } else {
          current
        }
      }
    }
  }

  fun retryCurrentVideo() {
    val current = _uiState.value.playback.currentItem ?: return
    val queue = _uiState.value.playback.queue.ifEmpty { listOf(current) }
    openVideo(current, queue)
  }

  fun toggleAudioOnlyPlayback(enabled: Boolean) {
    val state = _uiState.value
    if (state.isAudioOnlyMode == enabled) return
    val item = state.playback.currentItem
    val formatInfo = state.activeFormatInfo
    val resumePos = state.playback.positionMs
    _uiState.update { it.copy(isAudioOnlyMode = enabled) }
    if (item != null && formatInfo != null) {
      viewModelScope.launch(Dispatchers.IO) {
        applyResolvedFormatInfo(
          item = item,
          formatInfo = formatInfo,
          queue = state.playback.queue.ifEmpty { listOf(item) },
          audioOnly = enabled,
          maxQuality = state.settings.maxQualityHeight,
          startPositionMs = resumePos,
        )
      }
    }
  }

  fun setPlayerExpanded(expanded: Boolean) {
    _uiState.update { it.copy(isPlayerExpanded = expanded) }
  }

  fun closePlayer() {
    videoDetailJob?.cancel()
    if (playbackManager.uiState.value.isPlaying) {
      playbackManager.togglePlayPause()
    }
    _uiState.update {
      it.copy(
        isPlayerExpanded = false,
        activeStreamUrl = null,
        activeFormatInfo = null,
        streamState = StreamResolutionState.Idle,
        isAudioOnlyMode = false,
        activeDislikeData = null,
      )
    }
  }

  fun enqueueOfflineDownload(audioOnly: Boolean) {
    val item = _uiState.value.playback.currentItem ?: return
    val videoId = item.videoId ?: return
    val streamUrl = _uiState.value.activeStreamUrl
    if (streamUrl.isNullOrBlank()) {
      postMessage("No direct stream URL available to download yet")
      return
    }
    val quality = if (audioOnly) "audio" else "${_uiState.value.settings.maxQualityHeight}p"
    downloadManager.enqueue(
      videoId = videoId,
      title = _uiState.value.playback.displayTitle,
      author = item.author.orEmpty(),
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
    val state = _uiState.value
    val item = state.playback.currentItem
    val formatInfo = state.activeFormatInfo
    if (item != null && formatInfo != null && !state.isAudioOnlyMode) {
      val resumePos = state.playback.positionMs
      viewModelScope.launch(Dispatchers.IO) {
        applyResolvedFormatInfo(
          item = item,
          formatInfo = formatInfo,
          queue = state.playback.queue.ifEmpty { listOf(item) },
          audioOnly = false,
          maxQuality = height,
          startPositionMs = resumePos,
        )
      }
    }
  }

  /**
   * Starts Google OAuth 2.0 Device Authorization Flow directly via upstream MediaServiceCore
   * SignInService.signInObserve(), matching NewTube's reference device-code sign-in architecture.
   */
  fun startGoogleSignIn() {
    signInDisposable?.dispose()
    _uiState.update { it.copy(authState = AuthUiState.RequestingDeviceCode) }
    signInDisposable = serviceManager.signInService.signInObserve()
      .subscribeOn(Schedulers.io())
      .subscribe(
        { userCode ->
          if (!userCode.isNullOrBlank()) {
            _uiState.update {
              it.copy(
                authState = AuthUiState.DeviceCodeReady(
                  userCode = userCode,
                  verificationUrl = GOOGLE_ACTIVATE_URL,
                  remainingSeconds = 1800,
                  isWaiting = true,
                ),
              )
            }
          }
        },
        { err ->
          Log.e(TAG, "Device code sign-in error: ${err.message}")
          _uiState.update {
            it.copy(
              authState = AuthUiState.Failed(
                err.localizedMessage?.takeIf { m -> m.isNotBlank() } ?: "Google sign-in failed",
              ),
            )
          }
        },
        {
          val account = serviceManager.signInService.selectedAccount
          applyAccountState(account)
        },
      )
  }

  fun startReauthorization() {
    startGoogleSignIn()
  }

  fun cancelGoogleSignIn() {
    signInDisposable?.dispose()
    signInDisposable = null
    val active = serviceManager.signInService.selectedAccount?.takeIf { !it.isEmpty }
    _uiState.update {
      it.copy(
        authState = if (active != null) AuthUiState.Authorized(active) else AuthUiState.SignedOut,
      )
    }
  }

  fun signOut() {
    signInDisposable?.dispose()
    signInDisposable = null
    subsJob?.cancel()
    subsMoreJob?.cancel()
    watchLaterJob?.cancel()
    playlistsJob?.cancel()
    _uiState.update { it.copy(authState = AuthUiState.SigningOut) }
    viewModelScope.launch(Dispatchers.IO) {
      val current = serviceManager.signInService.selectedAccount
      if (current != null) {
        serviceManager.signInService.removeAccount(current)
      }
      serviceManager.invalidateCache()
      applyAccountState(serviceManager.signInService.selectedAccount, triggerHomeReload = true)
    }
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
    _uiState.update {
      it.copy(updateStatusMessage = UpdateCheckHelper.formatStatus(currentCode, currentName))
    }
  }

  fun postMessage(message: String) {
    _uiState.update { it.copy(snackbarMessage = message) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  private fun applyPlaybackSettings(settings: PlayerSettings) {
    playbackManager.setSponsorBlockEnabled(settings.sponsorBlockEnabled)
    playbackManager.setDeArrowEnabled(settings.deArrowEnabled)
    playbackManager.setQualityHeight(settings.maxQualityHeight)
  }

  private fun filterFeedItems(items: List<MediaItem>, hideShorts: Boolean): List<MediaItem> {
    return items
      .filter { item ->
        val vid = item.videoId
        !vid.isNullOrBlank() && (!hideShorts || !item.isShorts)
      }
      .distinctBy { it.videoId }
  }

  private fun MediaGroup?.toSuccessState(hideShorts: Boolean, defaultTitle: String): FeedState.Success {
    val raw = this?.mediaItems.orEmpty()
    val filtered = filterFeedItems(raw, hideShorts)
    return FeedState.Success(
      items = filtered,
      nextPageKey = this?.nextPageKey,
      isLoadingMore = false,
      sourceLabel = this?.title?.takeIf { it.isNotBlank() } ?: defaultTitle,
      sourceGroup = this,
    )
  }

  private fun mergeMediaGroups(
    groups: List<MediaGroup>,
    defaultTitle: String,
    hideShorts: Boolean,
  ): FeedState.Success {
    val firstNonEmpty = groups.firstOrNull { !it.mediaItems.isNullOrEmpty() } ?: groups.firstOrNull()
    val allItems = filterFeedItems(groups.flatMap { it.mediaItems.orEmpty() }, hideShorts)
    return FeedState.Success(
      items = allItems,
      nextPageKey = firstNonEmpty?.nextPageKey,
      isLoadingMore = false,
      sourceLabel = firstNonEmpty?.title?.takeIf { it.isNotBlank() } ?: defaultTitle,
      sourceGroup = firstNonEmpty,
    )
  }

  private fun Throwable.toErrorState(fallback: String): FeedState.Error {
    val kind = classifyFeedError()
    val msg = localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
    val lower = msg.lowercase()
    val statusCode = when {
      lower.contains("403") -> 403
      lower.contains("401") -> 401
      else -> 0
    }
    return FeedState.Error(
      message = msg,
      kind = kind,
      httpStatusCode = statusCode,
      requiresReauth = kind == FeedErrorKind.AUTH,
    )
  }

  private fun mergeUnique(existing: List<MediaItem>, added: List<MediaItem>): List<MediaItem> {
    if (added.isEmpty()) return existing
    val seen = HashSet<String>(existing.size + added.size)
    val merged = ArrayList<MediaItem>(existing.size + added.size)
    for (item in existing) {
      val vid = item.videoId ?: continue
      if (seen.add(vid)) merged.add(item)
    }
    for (item in added) {
      val vid = item.videoId ?: continue
      if (seen.add(vid)) merged.add(item)
    }
    return merged
  }

  override fun onCleared() {
    homeJob?.cancel()
    homeMoreJob?.cancel()
    subsJob?.cancel()
    subsMoreJob?.cancel()
    watchLaterJob?.cancel()
    playlistsJob?.cancel()
    searchJob?.cancel()
    videoDetailJob?.cancel()
    signInDisposable?.dispose()
    playbackManager.release()
    downloadManager.release()
    super.onCleared()
  }

  companion object {
    private const val TAG = "NewTubeViewModel"
    private const val GOOGLE_ACTIVATE_URL = "https://yt.be/activate"
    private const val KEY_WATCH_HISTORY = "watch_history_json"
    private const val KEY_HIDE_SHORTS = "hide_shorts"
    private const val KEY_SPONSORBLOCK = "sponsorblock_enabled"
    private const val KEY_DEARROW = "dearrow_enabled"
    private const val KEY_RYD = "ryd_enabled"
    private const val KEY_MAX_QUALITY = "max_quality_height"
  }
}
