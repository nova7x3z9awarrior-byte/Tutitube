package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.R
import com.example.ui.FoundationViewModel
import com.example.ui.Part1FoundationScreen
import com.example.ui.state.AccountLibraryFilter
import com.example.ui.state.NewTubeTab
import com.example.ui.state.NewTubeUiState
import com.example.ui.state.NewTubeViewModel

private data class NavDestination(
  val tab: NewTubeTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private val NAV_DESTINATIONS = listOf(
  NavDestination(NewTubeTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
  NavDestination(NewTubeTab.SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions),
  NavDestination(NewTubeTab.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History),
  NavDestination(NewTubeTab.DOWNLOADS, R.string.nav_downloads, Icons.Rounded.Download, Icons.Outlined.Download),
  NavDestination(NewTubeTab.YOU, R.string.nav_you, Icons.Rounded.Person, Icons.Outlined.Person),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewTubeApp(
  onEnterPip: () -> Unit,
  viewModel: NewTubeViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearSnackbar()
  }

  BackHandler(enabled = state.isPlayerExpanded) {
    viewModel.setPlayerExpanded(false)
  }
  BackHandler(enabled = !state.isPlayerExpanded && state.showDiagnostics) {
    viewModel.setShowDiagnostics(false)
  }
  BackHandler(enabled = !state.isPlayerExpanded && !state.showDiagnostics && state.isSearchOpen) {
    viewModel.setSearchOpen(false)
  }
  BackHandler(enabled = !state.isPlayerExpanded && !state.showDiagnostics && !state.isSearchOpen && state.currentTab != NewTubeTab.HOME) {
    viewModel.selectTab(NewTubeTab.HOME)
  }

  if (state.showDiagnostics) {
    val foundationViewModel: FoundationViewModel = viewModel()
    val foundationState by foundationViewModel.uiState.collectAsStateWithLifecycle()
    Column(modifier = Modifier.fillMaxSize()) {
      TopAppBar(
        title = { Text(stringResource(R.string.part1_headline)) },
        navigationIcon = {
          IconButton(onClick = { viewModel.setShowDiagnostics(false) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
      Part1FoundationScreen(
        state = foundationState,
        onRunChecks = foundationViewModel::runSelfChecks,
        onSimulateDoubleTap = foundationViewModel::onSimulateDoubleTap,
        onResetDoubleTap = foundationViewModel::onResetDoubleTap,
        onSelectMaxHeight = foundationViewModel::onSelectMaxHeight,
      )
    }
    return
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Box(modifier = Modifier.fillMaxSize()) {
      Row(modifier = Modifier.fillMaxSize()) {
        if (useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            NAV_DESTINATIONS.forEach { dest ->
              val selected = state.currentTab == dest.tab && !state.isSearchOpen
              NavigationRailItem(
                selected = selected,
                onClick = {
                  viewModel.setSearchOpen(false)
                  viewModel.selectTab(dest.tab)
                },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag("nav_rail_${dest.tab.name.lowercase()}"),
              )
            }
          }
        }

        Scaffold(
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          topBar = {
            if (state.isSearchOpen) {
              SearchTopBar(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                onSubmit = viewModel::submitSearch,
                onClose = { viewModel.setSearchOpen(false) },
              )
            } else {
              TopAppBar(
                title = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                    Text(
                      text = stringResource(R.string.app_name),
                      style = MaterialTheme.typography.titleLarge,
                    )
                  }
                },
                actions = {
                  if (state.currentTab == NewTubeTab.HOME || state.currentTab == NewTubeTab.SUBSCRIPTIONS) {
                    IconButton(
                      onClick = {
                        if (state.currentTab == NewTubeTab.HOME) viewModel.refreshHomeFeed()
                        else viewModel.refreshCurrentLibraryFeed()
                      },
                      modifier = Modifier.testTag("refresh_feed_button"),
                    ) {
                      Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                    }
                  }
                  IconButton(
                    onClick = { viewModel.setSearchOpen(true) },
                    modifier = Modifier.testTag("open_search_button"),
                  ) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search))
                  }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
              )
            }
          },
          bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
              if (!state.isPlayerExpanded && state.playback.currentItem != null) {
                MiniPlayerBar(
                  playback = state.playback,
                  onExpand = { viewModel.setPlayerExpanded(true) },
                  onTogglePlayPause = viewModel.playbackManager::togglePlayPause,
                  onClose = viewModel::closePlayer,
                )
              }
              if (!useRail) {
                NavigationBar(
                  containerColor = MaterialTheme.colorScheme.surface,
                  windowInsets = WindowInsets.navigationBars,
                ) {
                  NAV_DESTINATIONS.forEach { dest ->
                    val selected = state.currentTab == dest.tab && !state.isSearchOpen
                    NavigationBarItem(
                      selected = selected,
                      onClick = {
                        viewModel.setSearchOpen(false)
                        viewModel.selectTab(dest.tab)
                      },
                      icon = {
                        Icon(
                          imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                          contentDescription = stringResource(dest.labelRes),
                        )
                      },
                      label = { Text(stringResource(dest.labelRes)) },
                      modifier = Modifier.testTag("nav_bar_${dest.tab.name.lowercase()}"),
                    )
                  }
                }
              }
            }
          },
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
          ) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            ) {
              MainContent(
                state = state,
                viewModel = viewModel,
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = state.isPlayerExpanded && state.playback.currentItem != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
      ) {
        WatchPlayerOverlay(
          playback = state.playback,
          streamState = state.streamState,
          maxQualityHeight = state.settings.maxQualityHeight,
          isAudioOnlyMode = state.isAudioOnlyMode,
          dislikeData = state.activeDislikeData,
          player = viewModel.playbackManager.getPlayer(),
          onMinimize = { viewModel.setPlayerExpanded(false) },
          onClose = viewModel::closePlayer,
          onRetry = viewModel::retryCurrentVideo,
          onTogglePlayPause = viewModel.playbackManager::togglePlayPause,
          onSeekBy = viewModel.playbackManager::seekBy,
          onSelectSpeed = viewModel.playbackManager::setPlaybackSpeed,
          onSelectQuality = viewModel::setMaxQuality,
          onToggleAudioOnly = viewModel::toggleAudioOnlyPlayback,
          onToggleRepeat = viewModel.playbackManager::setRepeatEnabled,
          onEnterPip = onEnterPip,
          onSaveVideo = { viewModel.enqueueOfflineDownload(audioOnly = false) },
          onSaveAudio = { viewModel.enqueueOfflineDownload(audioOnly = true) },
        )
      }
    }
  }
}

@Composable
private fun MainContent(
  state: NewTubeUiState,
  viewModel: NewTubeViewModel,
) {
  if (state.isSearchOpen) {
    VideoFeedList(
      feedState = state.searchFeed,
      emptyIcon = Icons.Rounded.Search,
      emptyTitle = stringResource(R.string.search_empty_title),
      emptyDesc = stringResource(R.string.search_empty_desc),
      onRetry = viewModel::submitSearch,
      onVideoClick = viewModel::openVideo,
    )
    return
  }

  when (state.currentTab) {
    NewTubeTab.HOME -> VideoFeedList(
      feedState = state.homeFeed,
      emptyIcon = Icons.Outlined.Home,
      emptyTitle = stringResource(R.string.home_true_empty_title),
      emptyDesc = stringResource(R.string.home_true_empty_desc),
      onRetry = viewModel::refreshHomeFeed,
      onVideoClick = viewModel::openVideo,
      onLoadMore = viewModel::loadMoreHomeFeed,
      onReauthorize = {
        viewModel.selectTab(NewTubeTab.YOU)
        viewModel.startReauthorization()
      },
      onBrowseAnonymous = viewModel::loadAnonymousHomeFeed,
      reauthBannerMessage = if (state.homeNeedsReauth) {
        stringResource(R.string.label_home_reauth_banner)
      } else {
        null
      },
    )

    NewTubeTab.SUBSCRIPTIONS -> {
      if (state.account == null) {
        EmptyStateView(
          icon = Icons.Outlined.Subscriptions,
          title = stringResource(R.string.subs_signed_out_title),
          description = stringResource(R.string.subs_signed_out_desc),
          actionLabel = stringResource(R.string.action_open_you),
          onAction = { viewModel.selectTab(NewTubeTab.YOU) },
        )
      } else {
        Column(modifier = Modifier.fillMaxSize()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = state.accountLibraryFilter == AccountLibraryFilter.SUBSCRIPTIONS,
              onClick = { viewModel.selectAccountLibraryFilter(AccountLibraryFilter.SUBSCRIPTIONS) },
              label = { Text(stringResource(R.string.filter_subscriptions)) },
              modifier = Modifier.testTag("filter_subscriptions_chip"),
            )
            FilterChip(
              selected = state.accountLibraryFilter == AccountLibraryFilter.WATCH_LATER,
              onClick = { viewModel.selectAccountLibraryFilter(AccountLibraryFilter.WATCH_LATER) },
              label = { Text(stringResource(R.string.filter_watch_later)) },
              modifier = Modifier.testTag("filter_watch_later_chip"),
            )
            FilterChip(
              selected = state.accountLibraryFilter == AccountLibraryFilter.PLAYLISTS,
              onClick = { viewModel.selectAccountLibraryFilter(AccountLibraryFilter.PLAYLISTS) },
              label = { Text(stringResource(R.string.filter_playlists)) },
              modifier = Modifier.testTag("filter_playlists_chip"),
            )
          }

          val onReauthFromLibrary: () -> Unit = {
            viewModel.selectTab(NewTubeTab.YOU)
            viewModel.startReauthorization()
          }
          when (state.accountLibraryFilter) {
            AccountLibraryFilter.SUBSCRIPTIONS -> VideoFeedList(
              feedState = state.subsFeed,
              emptyIcon = Icons.Outlined.Subscriptions,
              emptyTitle = stringResource(R.string.subs_true_empty_title),
              emptyDesc = stringResource(R.string.subs_true_empty_desc),
              onRetry = viewModel::refreshSubscriptionsFeed,
              onVideoClick = viewModel::openVideo,
              onLoadMore = viewModel::loadMoreSubscriptionsFeed,
              onReauthorize = onReauthFromLibrary,
              modifier = Modifier.weight(1f),
            )
            AccountLibraryFilter.WATCH_LATER -> VideoFeedList(
              feedState = state.watchLaterFeed,
              emptyIcon = Icons.Outlined.Subscriptions,
              emptyTitle = stringResource(R.string.watch_later_empty_title),
              emptyDesc = stringResource(R.string.watch_later_empty_desc),
              onRetry = viewModel::refreshWatchLaterFeed,
              onVideoClick = viewModel::openVideo,
              onReauthorize = onReauthFromLibrary,
              modifier = Modifier.weight(1f),
            )
            AccountLibraryFilter.PLAYLISTS -> VideoFeedList(
              feedState = state.playlistsFeed,
              emptyIcon = Icons.Outlined.Subscriptions,
              emptyTitle = stringResource(R.string.playlists_empty_title),
              emptyDesc = stringResource(R.string.playlists_empty_desc),
              onRetry = viewModel::refreshPlaylistsFeed,
              onVideoClick = viewModel::openVideo,
              onReauthorize = onReauthFromLibrary,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    NewTubeTab.HISTORY -> HistoryScreen(
      historyItems = state.historyItems,
      onVideoClick = viewModel::openVideo,
      onClearHistory = viewModel::clearHistory,
    )

    NewTubeTab.DOWNLOADS -> DownloadsScreen(
      downloads = state.downloads,
      downloadsPath = state.downloadsPath,
      onCancelDownload = viewModel::cancelDownload,
      onDeleteDownload = viewModel::deleteDownload,
    )

    NewTubeTab.YOU -> YouAndSettingsScreen(
      state = state,
      appVersionCode = BuildConfig.VERSION_CODE,
      appVersionName = BuildConfig.VERSION_NAME,
      onStartGoogleSignIn = viewModel::startGoogleSignIn,
      onCancelGoogleSignIn = viewModel::cancelGoogleSignIn,
      onSignOut = viewModel::signOut,
      onShowMessage = viewModel::postMessage,
      onPairTv = viewModel::pairTv,
      onToggleHideShorts = viewModel::toggleHideShorts,
      onToggleSponsorBlock = viewModel::toggleSponsorBlock,
      onToggleDeArrow = viewModel::toggleDeArrow,
      onToggleRyd = viewModel::toggleRyd,
      onSelectMaxQuality = viewModel::setMaxQuality,
      onCheckUpdates = viewModel::checkForUpdates,
      onOpenDiagnostics = { viewModel.setShowDiagnostics(true) },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
  query: String,
  onQueryChange: (String) -> Unit,
  onSubmit: () -> Unit,
  onClose: () -> Unit,
) {
  TopAppBar(
    navigationIcon = {
      IconButton(onClick = onClose, modifier = Modifier.testTag("close_search_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_close_search))
      }
    },
    title = {
      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
              Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
            }
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("search_query_input"),
      )
    },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
  )
}
