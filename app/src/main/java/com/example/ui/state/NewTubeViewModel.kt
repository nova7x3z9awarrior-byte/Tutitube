package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.auth.AndroidAuthSessionStore
import com.example.auth.AuthSessionStore
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.liskovsoft.appupdatechecker2.AppUpdateChecker
import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.AuthPollResult
import com.liskovsoft.mediaserviceinterfaces.data.AuthSession
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind
import com.liskovsoft.mediaserviceinterfaces.data.FeedException
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeContentService
import com.liskovsoft.youtubeapi.service.YouTubeMediaService
import io.github.aleixrodriala.newtube.services.downloads.OfflineDownloadManager
import io.github.aleixrodriala.newtube.services.playback.PlaybackManager
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NewTubeViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = GlobalPreferences.instance(application)
  private val mediaService = YouTubeMediaService.instance()
  private val sessionStore: AuthSessionStore = AndroidAuthSessionStore(application)
  private val tvPairingClient = TvRemotePairingClient()
  val playbackManager = PlaybackManager(application, mediaService)
  private val downloadManager = OfflineDownloadManager(application)

  private val oauthClientId: String = BuildConfig.YOUTUBE_OAUTH_CLIENT_ID.trim()
  private val oauthClientSecret: String = BuildConfig.YOUTUBE_OAUTH_CLIENT_SECRET.trim()

  private var homeJob: Job? = null
  private var homeMoreJob: Job? = null
  private var subsJob: Job? = null
  private var subsMoreJob: Job? = null
  private var watchLaterJob: Job? = null
  private var playlistsJob: Job? = null
  private var searchJob: Job? = null
  private var videoDetailJob: Job? = null
  private var authJob: Job? = null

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
    (mediaService.contentService as? YouTubeContentService)?.apply {
      setVisitorDataStore(
        object : YouTubeContentService.VisitorDataStore {
          override fun load(): String = prefs.getString(KEY_VISITOR_DATA, "")
          override fun save(visitorData: String) = prefs.putString(KEY_VISITOR_DATA, visitorData)
          override fun clear() = prefs.putString(KEY_VISITOR_DATA, "")
        },
      )
      setAuthFailureListener(
        object : ContentService.AuthFailureListener {
          override fun onInsufficientScopes(endpoint: String, reason: String) {
            handleReauthRequired(
              rejectedScope = mediaService.signInService.grantedScope,
              reason = reason.ifBlank {
                "Google session does not have the required YouTube access permissions. Please reauthorize."
              },
            )
          }

          override fun onUnauthorized(endpoint: String, reason: String) {
            handleReauthRequired(
              rejectedScope = mediaService.signInService.grantedScope,
              reason = "Your Google session expired and could not be refreshed. Please reauthorize.",
            )
          }
        },
      )
      setTokenRefreshHandler {
        val current = mediaService.signInService.currentSession ?: return@setTokenRefreshHandler null
        if (current.isReauthRequired || current.isScopeExplicitlyInsufficient) {
          return@setTokenRefreshHandler null
        }
        val refreshed = tryRefreshSession(current) ?: return@setTokenRefreshHandler null
        if (refreshed.isReauthRequired || refreshed.isScopeExplicitlyInsufficient) {
          handleReauthRequired(
            rejectedScope = refreshed.grantedScope,
            reason = "Refreshed token is missing required YouTube permissions. Please reauthorize.",
          )
          return@setTokenRefreshHandler null
        }
        mediaService.signInService.setSession(refreshed)
        refreshed.accessToken.takeIf { it.isNotBlank() }
      }
    }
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

    restoreSavedSessionAndLoadHome()
  }

  private fun handleReauthRequired(rejectedScope: String, reason: String) {
    val existing = mediaService.signInService.currentSession
    val preservedAccount = existing?.accountInfo ?: _uiState.value.account
    val reauthSession = existing?.asReauthRequired(rejectedScope)
      ?: preservedAccount?.let { AuthSession("", "", 0L, it, rejectedScope, true) }
    if (reauthSession != null) {
      mediaService.signInService.setSession(reauthSession)
      runCatching { sessionStore.save(reauthSession) }
    } else {
      mediaService.signInService.signOut()
      runCatching { sessionStore.clear() }
    }
    _uiState.update {
      it.copy(
        account = preservedAccount,
        authState = AuthUiState.ReauthorizationRequired(preservedAccount, reason),
        homeNeedsReauth = true,
        homeReauthReason = reason,
      )
    }
  }

  private fun restoreSavedSessionAndLoadHome() {
    viewModelScope.launch(Dispatchers.IO) {
      val saved = runCatching { sessionStore.load() }.getOrNull()
      if (saved != null) {
        if (saved.isReauthRequired || saved.isScopeExplicitlyInsufficient) {
          val reason = "Your Google session needs YouTube access permissions. Tap Reauthorize and approve YouTube access."
          val marked = saved.asReauthRequired(saved.grantedScope)
          mediaService.signInService.setSession(marked)
          runCatching { sessionStore.save(marked) }
          _uiState.update {
            it.copy(
              account = marked.accountInfo,
              authState = AuthUiState.ReauthorizationRequired(marked.accountInfo, reason),
              homeNeedsReauth = true,
              homeReauthReason = reason,
            )
          }
          Log.w(TAG, "Persisted Google session requires reauthorization (insufficient YouTube scope)")
        } else {
          val restored = ensureFreshSession(saved)
          if (restored != null && !restored.isReauthRequired && !restored.isScopeExplicitlyInsufficient) {
            mediaService.signInService.setSession(restored)
            val account = restored.accountInfo ?: AccountInfo("", "Google Account", "", "")
            _uiState.update {
              it.copy(
                account = account,
                authState = AuthUiState.Authorized(account),
                homeNeedsReauth = false,
                homeReauthReason = null,
              )
            }
            Log.i(TAG, "Restored persisted Google session (hasYouTubeScope=${AuthSession.hasYouTubeScope(restored.grantedScope)})")
          } else if (restored != null && (restored.isReauthRequired || restored.isScopeExplicitlyInsufficient)) {
            val reason = "Refreshed token is missing required YouTube permissions. Please reauthorize."
            mediaService.signInService.setSession(restored)
            runCatching { sessionStore.save(restored) }
            _uiState.update {
              it.copy(
                account = restored.accountInfo,
                authState = AuthUiState.ReauthorizationRequired(restored.accountInfo, reason),
                homeNeedsReauth = true,
                homeReauthReason = reason,
              )
            }
          } else {
            val preservedAccount = saved.accountInfo
            if (preservedAccount != null) {
              val expired = saved.asReauthRequired(saved.grantedScope)
              mediaService.signInService.setSession(expired)
              runCatching { sessionStore.save(expired) }
              val reason = "Your Google session expired and could not be refreshed. Please reauthorize."
              _uiState.update {
                it.copy(
                  account = preservedAccount,
                  authState = AuthUiState.ReauthorizationRequired(preservedAccount, reason),
                  homeNeedsReauth = true,
                  homeReauthReason = reason,
                )
              }
            } else {
              sessionStore.clear()
              mediaService.signInService.signOut()
              _uiState.update {
                it.copy(
                  account = null,
                  authState = AuthUiState.SignedOut,
                  homeNeedsReauth = false,
                  homeReauthReason = null,
                )
              }
            }
          }
        }
      }
      refreshHomeFeed(allowConcurrentCancel = false)
    }
  }

  private fun ensureFreshSession(session: AuthSession): AuthSession? {
    val now = System.currentTimeMillis()
    if (!session.isExpired(now, TOKEN_REFRESH_SKEW_MS)) {
      return session
    }
    return tryRefreshSession(session)
  }

  private fun tryRefreshSession(session: AuthSession): AuthSession? {
    if (session.refreshToken.isBlank()) {
      return null
    }
    val now = System.currentTimeMillis()
    return runCatching {
      val config = mediaService.constantsService.resolveOAuthConfig(oauthClientId, oauthClientSecret)
      val refreshed = mediaService.signInService.refreshAccessToken(
        config.clientId,
        config.clientSecret,
        session.refreshToken,
        session.grantedScope,
      )
      val expiresAt = now + refreshed.expiresInSeconds * 1_000L
      val updated = session.withRefreshedToken(
        refreshed.accessToken,
        refreshed.refreshToken,
        expiresAt,
        refreshed.scope,
      )
      sessionStore.save(updated)
      updated
    }.getOrNull()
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
      val result = runCatching { mediaService.contentService.search(query, hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(searchFeed = group.toSuccessState()) },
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
    val forceAnonymous = _uiState.value.homeNeedsReauth || mediaService.signInService.isReauthRequired
    homeJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        if (forceAnonymous) {
          mediaService.contentService.getAnonymousHomeFeed(hideShorts)
        } else {
          mediaService.contentService.getHomeFeed(hideShorts)
        }
      }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(homeFeed = group.toSuccessState()) },
          onFailure = { err -> state.copy(homeFeed = err.toErrorState("Unable to load Home feed")) },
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
      val result = runCatching { mediaService.contentService.getAnonymousHomeFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(homeFeed = group.toSuccessState()) },
          onFailure = { err -> state.copy(homeFeed = err.toErrorState("Unable to load public Home feed")) },
        )
      }
    }
  }

  fun loadMoreHomeFeed() {
    val current = _uiState.value.homeFeed as? FeedState.Success ?: return
    if (!current.hasNextPage || current.isLoadingMore || homeMoreJob?.isActive == true) return
    val nextKey = current.nextPageKey ?: return
    val hideShorts = _uiState.value.settings.hideShorts
    _uiState.update { state ->
      val feed = state.homeFeed as? FeedState.Success ?: return@update state
      state.copy(homeFeed = feed.copy(isLoadingMore = true))
    }
    homeMoreJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.continueGroup(current.sourceLabel, nextKey, hideShorts) }
      _uiState.update { state ->
        val feed = state.homeFeed as? FeedState.Success ?: return@update state
        result.fold(
          onSuccess = { page ->
            val merged = mergeUnique(feed.items, page.items)
            state.copy(
              homeFeed = feed.copy(
                items = merged,
                nextPageKey = page.nextPageKey,
                isLoadingMore = false,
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
    if (isAccountReauthBlocked()) {
      _uiState.update {
        it.copy(subsFeed = reauthRequiredFeedError("Subscriptions"))
      }
      return
    }
    subsJob?.cancel()
    subsMoreJob?.cancel()
    _uiState.update { it.copy(subsFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    subsJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.getSubscriptionsFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(subsFeed = group.toSuccessState()) },
          onFailure = { err -> state.copy(subsFeed = err.toErrorState("Unable to load subscriptions")) },
        )
      }
    }
  }

  fun loadMoreSubscriptionsFeed() {
    val current = _uiState.value.subsFeed as? FeedState.Success ?: return
    if (!current.hasNextPage || current.isLoadingMore || subsMoreJob?.isActive == true) return
    val nextKey = current.nextPageKey ?: return
    val hideShorts = _uiState.value.settings.hideShorts
    _uiState.update { state ->
      val feed = state.subsFeed as? FeedState.Success ?: return@update state
      state.copy(subsFeed = feed.copy(isLoadingMore = true))
    }
    subsMoreJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.continueGroup("Subscriptions", nextKey, hideShorts) }
      _uiState.update { state ->
        val feed = state.subsFeed as? FeedState.Success ?: return@update state
        result.fold(
          onSuccess = { page ->
            state.copy(
              subsFeed = feed.copy(
                items = mergeUnique(feed.items, page.items),
                nextPageKey = page.nextPageKey,
                isLoadingMore = false,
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
    if (isAccountReauthBlocked()) {
      _uiState.update { it.copy(watchLaterFeed = reauthRequiredFeedError("Watch Later")) }
      return
    }
    watchLaterJob?.cancel()
    _uiState.update { it.copy(watchLaterFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    watchLaterJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.getWatchLaterFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(watchLaterFeed = group.toSuccessState()) },
          onFailure = { err -> state.copy(watchLaterFeed = err.toErrorState("Unable to load Watch Later")) },
        )
      }
    }
  }

  fun refreshPlaylistsFeed() {
    if (_uiState.value.account == null) return
    if (isAccountReauthBlocked()) {
      _uiState.update { it.copy(playlistsFeed = reauthRequiredFeedError("Playlists")) }
      return
    }
    playlistsJob?.cancel()
    _uiState.update { it.copy(playlistsFeed = FeedState.Loading) }
    val hideShorts = _uiState.value.settings.hideShorts
    playlistsJob = viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching { mediaService.contentService.getPlaylistsFeed(hideShorts) }
      _uiState.update { state ->
        result.fold(
          onSuccess = { group -> state.copy(playlistsFeed = group.toSuccessState()) },
          onFailure = { err -> state.copy(playlistsFeed = err.toErrorState("Unable to load Playlists")) },
        )
      }
    }
  }

  private fun isAccountReauthBlocked(): Boolean {
    return mediaService.signInService.isReauthRequired
      || _uiState.value.authState is AuthUiState.ReauthorizationRequired
      || mediaService.signInService.accessToken.isNullOrBlank()
  }

  private fun reauthRequiredFeedError(sectionName: String): FeedState.Error {
    val reason = _uiState.value.homeReauthReason
      ?: "YouTube access permissions are missing or expired. Reauthorize your Google account to load $sectionName."
    return FeedState.Error(
      message = reason,
      kind = FeedErrorKind.AUTH,
      httpStatusCode = 403,
      requiresReauth = true,
    )
  }

  fun openVideo(item: MediaItem, queue: List<MediaItem> = listOf(item)) {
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
      val formatResult = runCatching { mediaService.mediaItemService.getFormatInfo(item.videoId) }
      if (_uiState.value.playback.currentItem?.videoId == item.videoId) {
        formatResult.fold(
          onSuccess = { formatInfo ->
            applyResolvedFormatInfo(
              item = item,
              formatInfo = formatInfo,
              queue = queue,
              audioOnly = _uiState.value.isAudioOnlyMode,
              maxQuality = _uiState.value.settings.maxQualityHeight,
              startPositionMs = 0L,
            )
          },
          onFailure = { err ->
            Log.e(TAG, "Stream resolution failed for ${item.videoId}: ${err.message}")
            _uiState.update { current ->
              if (current.playback.currentItem?.videoId == item.videoId) {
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

  private suspend fun applyResolvedFormatInfo(
    item: MediaItem,
    formatInfo: MediaItemFormatInfo,
    queue: List<MediaItem>,
    audioOnly: Boolean,
    maxQuality: Int,
    startPositionMs: Long,
  ) {
    val status = formatInfo.playabilityStatus
    if (!status.isPlayable) {
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == item.videoId) {
          current.copy(
            activeStreamUrl = null,
            activeFormatInfo = formatInfo,
            streamState = StreamResolutionState.Unavailable(status.kind, status.reason),
          )
        } else {
          current
        }
      }
      return
    }

    val selectedUrl = formatInfo.selectPlayableStreamUrl(maxQuality, audioOnly)
    if (!selectedUrl.isNullOrBlank()) {
      val qualityLabel = resolveQualityLabel(formatInfo, selectedUrl, audioOnly, maxQuality)
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == item.videoId) {
          current.copy(
            activeStreamUrl = selectedUrl,
            activeFormatInfo = formatInfo,
            isAudioOnlyMode = audioOnly,
            streamState = StreamResolutionState.Ready(
              streamUrl = selectedUrl,
              clientUsed = formatInfo.clientUsed,
              qualityLabel = qualityLabel,
              isAudioOnly = audioOnly,
            ),
          )
        } else {
          current
        }
      }
      if (_uiState.value.playback.currentItem?.videoId == item.videoId) {
        withContext(Dispatchers.Main.immediate) {
          playbackManager.playItem(
            item = item,
            streamUrl = selectedUrl,
            queue = queue,
            startPositionMs = startPositionMs,
            refreshEnhancements = false,
          )
        }
      }
    } else if (formatInfo.hasCipheredOnlyFormats()) {
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == item.videoId) {
          current.copy(
            activeStreamUrl = null,
            activeFormatInfo = formatInfo,
            streamState = StreamResolutionState.CipherRequired(
              cipherCount = formatInfo.cipheredFormatCount,
              hasNParam = formatInfo.hasNParamInFormats(),
              clientUsed = formatInfo.clientUsed,
            ),
          )
        } else {
          current
        }
      }
    } else {
      val clientTag = formatInfo.clientUsed.takeIf { it.isNotBlank() } ?: "unknown client"
      _uiState.update { current ->
        if (current.playback.currentItem?.videoId == item.videoId) {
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

  private fun resolveQualityLabel(
    formatInfo: MediaItemFormatInfo,
    selectedUrl: String,
    audioOnly: Boolean,
    maxQuality: Int,
  ): String {
    if (audioOnly) return "Audio"
    val matchingFormat = formatInfo.formats.firstOrNull { it.directUrl == selectedUrl }
    return when {
      matchingFormat != null && matchingFormat.height > 0 -> "${matchingFormat.height}p"
      selectedUrl == formatInfo.hlsManifestUrl -> "HLS"
      selectedUrl == formatInfo.dashManifestUrl -> "DASH"
      else -> "${maxQuality}p"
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
   * Starts Google OAuth 2.0 Device Authorization Flow using build-time configured credentials.
   * Never prompts end users for OAuth Client IDs and never invents fake credentials.
   */
  fun startGoogleSignIn() {
    authJob?.cancel()
    _uiState.update { it.copy(authState = AuthUiState.FetchingConfig) }
    authJob = viewModelScope.launch(Dispatchers.IO) {
      val config = runCatching {
        mediaService.constantsService.resolveOAuthConfig(oauthClientId, oauthClientSecret)
      }.getOrElse { err ->
        _uiState.update {
          it.copy(
            authState = AuthUiState.ConfigurationError(
              err.localizedMessage ?: "Unable to load OAuth configuration",
            ),
          )
        }
        return@launch
      }

      _uiState.update { it.copy(authState = AuthUiState.RequestingDeviceCode) }
      val codeResult = runCatching { mediaService.signInService.requestDeviceCode(config.clientId) }
      val deviceCode = codeResult.getOrElse { err ->
        _uiState.update {
          it.copy(authState = AuthUiState.Failed(err.localizedMessage ?: "Failed to request device code"))
        }
        return@launch
      }

      if (deviceCode.userCode.isBlank() || deviceCode.verificationUrl.isBlank() || deviceCode.deviceCode.isBlank()) {
        _uiState.update { it.copy(authState = AuthUiState.Failed("Incomplete device-code response from Google")) }
        return@launch
      }

      val expiresAtMs = System.currentTimeMillis() + deviceCode.expiresInSeconds.coerceAtLeast(60) * 1_000L
      var pollIntervalMs = deviceCode.intervalSeconds.coerceAtLeast(5) * 1_000L
      var nextPollAtMs = System.currentTimeMillis() + pollIntervalMs

      while (isActive) {
        val now = System.currentTimeMillis()
        val remaining = ((expiresAtMs - now) / 1_000L).toInt().coerceAtLeast(0)
        if (remaining <= 0) {
          _uiState.update { it.copy(authState = AuthUiState.CodeExpired) }
          return@launch
        }
        _uiState.update {
          it.copy(
            authState = AuthUiState.DeviceCodeReady(
              userCode = deviceCode.userCode,
              verificationUrl = deviceCode.verificationUrl,
              remainingSeconds = remaining,
              isWaiting = true,
            ),
          )
        }

        if (now >= nextPollAtMs) {
          val poll = runCatching {
            mediaService.signInService.pollForToken(config.clientId, config.clientSecret, deviceCode.deviceCode)
          }.getOrElse { err ->
            Log.w(TAG, "OAuth poll transient failure: ${err.message}")
            nextPollAtMs = System.currentTimeMillis() + pollIntervalMs
            delay(1_000L)
            continue
          }

          when (poll.status) {
            AuthPollResult.Status.SUCCESS -> {
              val tokens = poll.tokenResponse ?: run {
                _uiState.update { it.copy(authState = AuthUiState.Failed("Missing token response")) }
                return@launch
              }
              val account = runCatching {
                mediaService.signInService.fetchAccountInfo(tokens.accessToken)
              }.getOrElse {
                _uiState.value.account ?: AccountInfo("", "Google Account", "", "")
              }
              val grantedScope = tokens.scope.trim()
              if (AuthSession.isScopeExplicitlyInsufficient(grantedScope)) {
                val reason = "Google did not grant YouTube access permissions. Tap Reauthorize and check the YouTube access permission on Google's consent screen."
                val marker = AuthSession("", "", 0L, account, grantedScope, true)
                sessionStore.save(marker)
                mediaService.signInService.setSession(marker)
                (mediaService.contentService as? YouTubeContentService)?.invalidateHomeCache()
                _uiState.update {
                  it.copy(
                    account = account,
                    authState = AuthUiState.ReauthorizationRequired(account, reason),
                    homeNeedsReauth = true,
                    homeReauthReason = reason,
                    subsFeed = reauthRequiredFeedError("Subscriptions"),
                    watchLaterFeed = FeedState.Idle,
                    playlistsFeed = FeedState.Idle,
                  )
                }
                Log.w(TAG, "OAuth token issued without YouTube scope; prompting reauthorization")
                loadAnonymousHomeFeed()
                return@launch
              }

              val session = AuthSession(
                tokens.accessToken,
                tokens.refreshToken,
                System.currentTimeMillis() + tokens.expiresInSeconds * 1_000L,
                account,
                grantedScope,
                false,
              )
              sessionStore.save(session)
              mediaService.signInService.setSession(session)
              (mediaService.contentService as? YouTubeContentService)?.invalidateHomeCache()
              _uiState.update {
                it.copy(
                  account = account,
                  authState = AuthUiState.Authorized(account),
                  homeNeedsReauth = false,
                  homeReauthReason = null,
                  subsFeed = FeedState.Idle,
                  watchLaterFeed = FeedState.Idle,
                  playlistsFeed = FeedState.Idle,
                )
              }
              refreshHomeFeed()
              refreshSubscriptionsFeed()
              return@launch
            }
            AuthPollResult.Status.PENDING -> {
              nextPollAtMs = System.currentTimeMillis() + pollIntervalMs
            }
            AuthPollResult.Status.SLOW_DOWN -> {
              pollIntervalMs += SLOW_DOWN_INCREMENT_MS
              nextPollAtMs = System.currentTimeMillis() + pollIntervalMs
            }
            AuthPollResult.Status.ACCESS_DENIED -> {
              _uiState.update { it.copy(authState = AuthUiState.AccessDenied(poll.errorMessage)) }
              return@launch
            }
            AuthPollResult.Status.EXPIRED_TOKEN -> {
              _uiState.update { it.copy(authState = AuthUiState.CodeExpired) }
              return@launch
            }
            AuthPollResult.Status.ERROR -> {
              _uiState.update { it.copy(authState = AuthUiState.Failed(poll.errorMessage)) }
              return@launch
            }
          }
        }
        delay(1_000L)
      }
    }
  }

  fun startReauthorization() {
    startGoogleSignIn()
  }

  fun cancelGoogleSignIn() {
    authJob?.cancel()
    _uiState.update { state ->
      val nextAuth = when {
        mediaService.signInService.isReauthRequired || state.homeNeedsReauth ->
          AuthUiState.ReauthorizationRequired(
            state.account,
            state.homeReauthReason
              ?: "YouTube access permissions are missing or expired. Please reauthorize.",
          )
        state.account != null -> AuthUiState.Authorized(state.account)
        else -> AuthUiState.SignedOut
      }
      state.copy(authState = nextAuth)
    }
  }

  fun signOut() {
    authJob?.cancel()
    subsJob?.cancel()
    subsMoreJob?.cancel()
    watchLaterJob?.cancel()
    playlistsJob?.cancel()
    _uiState.update { it.copy(authState = AuthUiState.SigningOut) }
    viewModelScope.launch(Dispatchers.IO) {
      sessionStore.clear()
      mediaService.signInService.signOut()
      (mediaService.contentService as? YouTubeContentService)?.invalidateHomeCache()
      _uiState.update {
        it.copy(
          account = null,
          authState = AuthUiState.SignedOut,
          homeNeedsReauth = false,
          homeReauthReason = null,
          subsFeed = FeedState.Idle,
          watchLaterFeed = FeedState.Idle,
          playlistsFeed = FeedState.Idle,
        )
      }
      refreshHomeFeed()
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

  private fun MediaGroup.toSuccessState(): FeedState.Success = FeedState.Success(
    items = items.distinctBy { it.videoId },
    nextPageKey = nextPageKey,
    isLoadingMore = false,
    sourceLabel = title,
  )

  private fun Throwable.toErrorState(fallback: String): FeedState.Error {
    return if (this is FeedException) {
      FeedState.Error(
        message = message?.takeIf { it.isNotBlank() } ?: fallback,
        kind = kind,
        httpStatusCode = httpStatusCode,
        requiresReauth = isInsufficientScope() || (kind == FeedErrorKind.AUTH && httpStatusCode == 401),
      )
    } else {
      FeedState.Error(
        message = localizedMessage?.takeIf { it.isNotBlank() } ?: fallback,
        kind = FeedErrorKind.UNKNOWN,
      )
    }
  }

  private fun mergeUnique(existing: List<MediaItem>, added: List<MediaItem>): List<MediaItem> {
    if (added.isEmpty()) return existing
    val seen = HashSet<String>(existing.size + added.size)
    val merged = ArrayList<MediaItem>(existing.size + added.size)
    for (item in existing) {
      if (seen.add(item.videoId)) merged.add(item)
    }
    for (item in added) {
      if (seen.add(item.videoId)) merged.add(item)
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
    authJob?.cancel()
    playbackManager.release()
    downloadManager.release()
    super.onCleared()
  }

  companion object {
    private const val TAG = "NewTubeViewModel"
    private const val TOKEN_REFRESH_SKEW_MS = 60_000L
    private const val SLOW_DOWN_INCREMENT_MS = 5_000L
    private const val KEY_WATCH_HISTORY = "watch_history_json"
    private const val KEY_VISITOR_DATA = "anonymous_visitor_data"
    private const val KEY_HIDE_SHORTS = "hide_shorts"
    private const val KEY_SPONSORBLOCK = "sponsorblock_enabled"
    private const val KEY_DEARROW = "dearrow_enabled"
    private const val KEY_RYD = "ryd_enabled"
    private const val KEY_MAX_QUALITY = "max_quality_height"
  }
}
