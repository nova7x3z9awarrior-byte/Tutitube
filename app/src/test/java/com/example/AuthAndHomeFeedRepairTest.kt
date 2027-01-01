package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.VideoFeedList
import com.example.ui.screens.YouAndSettingsScreen
import com.example.ui.state.AuthUiState
import com.example.ui.state.FeedErrorKind
import com.example.ui.state.FeedState
import com.example.ui.state.LocalMediaItem
import com.example.ui.state.NewTubeUiState
import com.example.ui.state.classifyFeedError
import com.example.ui.theme.NewTubeTheme
import com.liskovsoft.mediaserviceinterfaces.oauth.Account
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndHomeFeedRepairTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun demoAccount(): Account = object : Account {
    override fun getId(): Int = 1
    override fun getName(): String = "Test User"
    override fun getEmail(): String = "test@example.com"
    override fun getAvatarImageUrl(): String = ""
    override fun isSelected(): Boolean = true
    override fun isEmpty(): Boolean = false
  }

  @Test
  fun classifyFeedError_categorizesNetworkHttpParseAndAuthErrors() {
    assertEquals(FeedErrorKind.NETWORK, SocketTimeoutException("Read timed out").classifyFeedError())
    assertEquals(FeedErrorKind.AUTH, IllegalStateException("HTTP 403 Forbidden").classifyFeedError())
    assertEquals(FeedErrorKind.AUTH, IllegalStateException("HTTP 401 Unauthorized").classifyFeedError())
    assertEquals(FeedErrorKind.PARSE, IllegalStateException("Invalid JSON response").classifyFeedError())
    assertEquals(FeedErrorKind.HTTP, IllegalStateException("HTTP 500 Internal Server Error").classifyFeedError())
    assertEquals(FeedErrorKind.UNKNOWN, IllegalStateException("Unexpected error").classifyFeedError())
  }

  @Test
  fun videoFeedList_rendersErrorStateWithoutNoVideosLoadedYetPlaceholder() {
    val sample = LocalMediaItem("abc123def45", "Real Video Title", "Real Channel", mDurationMs = 120_000L, mPublishedText = "2d ago")

    composeTestRule.setContent {
      NewTubeTheme {
        VideoFeedList(
          feedState = FeedState.Error("Request timed out", FeedErrorKind.NETWORK),
          emptyIcon = Icons.Outlined.Home,
          emptyTitle = "No videos returned",
          emptyDesc = "Empty description",
          onRetry = {},
          onVideoClick = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("feed_error_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("Network connection failed").assertIsDisplayed()
    composeTestRule.onNodeWithText("Request timed out").assertIsDisplayed()
    composeTestRule.onNodeWithText("No videos returned").assertDoesNotExist()
    composeTestRule.onNodeWithText("No videos loaded yet").assertDoesNotExist()
    assertEquals("Real Video Title", sample.title)
  }

  @Test
  fun videoFeedList_rendersEmptySuccessStateAndConfigError() {
    composeTestRule.setContent {
      NewTubeTheme {
        VideoFeedList(
          feedState = FeedState.Success(items = emptyList()),
          emptyIcon = Icons.Outlined.Home,
          emptyTitle = "No videos returned",
          emptyDesc = "Empty feed response",
          onRetry = {},
          onVideoClick = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("feed_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("No videos returned").assertIsDisplayed()
  }

  @Test
  fun videoFeedList_rendersConfigErrorState() {
    composeTestRule.setContent {
      NewTubeTheme {
        VideoFeedList(
          feedState = FeedState.Error("Upstream config unreachable", FeedErrorKind.CONFIG),
          emptyIcon = Icons.Outlined.Home,
          emptyTitle = "No videos returned",
          emptyDesc = "Empty",
          onRetry = {},
          onVideoClick = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("feed_error_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("Configuration error").assertIsDisplayed()
  }

  @Test
  fun youAndSettingsScreen_signedOutShowsOneTapConnectWithoutClientIdField() {
    var signInClicks = 0
    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(authState = AuthUiState.SignedOut),
          appVersionCode = 1,
          appVersionName = "1.0",
          onStartGoogleSignIn = { signInClicks++ },
          onCancelGoogleSignIn = {},
          onSignOut = {},
          onShowMessage = {},
          onPairTv = {},
          onToggleHideShorts = {},
          onToggleSponsorBlock = {},
          onToggleDeArrow = {},
          onToggleRyd = {},
          onSelectMaxQuality = {},
          onCheckUpdates = { _, _ -> },
          onOpenDiagnostics = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("oauth_client_id_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("connect_google_account_button").assertIsDisplayed().performClick()
    assertEquals(1, signInClicks)
  }

  @Test
  fun youAndSettingsScreen_deviceCodeReadyDisplaysCodeAndYtActivateUrl() {
    var cancelled = 0
    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(
            authState = AuthUiState.DeviceCodeReady(
              userCode = "WXYZ-1234",
              verificationUrl = "https://yt.be/activate",
              remainingSeconds = 1200,
              isWaiting = true,
            ),
          ),
          appVersionCode = 1,
          appVersionName = "1.0",
          onStartGoogleSignIn = {},
          onCancelGoogleSignIn = { cancelled++ },
          onSignOut = {},
          onShowMessage = {},
          onPairTv = {},
          onToggleHideShorts = {},
          onToggleSponsorBlock = {},
          onToggleDeArrow = {},
          onToggleRyd = {},
          onSelectMaxQuality = {},
          onCheckUpdates = { _, _ -> },
          onOpenDiagnostics = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("oauth_client_id_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("auth_device_code_box").assertIsDisplayed()
    composeTestRule.onNodeWithText("WXYZ-1234").assertIsDisplayed()
    composeTestRule.onNodeWithText("https://yt.be/activate").assertIsDisplayed()
    composeTestRule.onNodeWithTag("open_google_auth_page_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_google_auth_button").performClick()
    assertEquals(1, cancelled)
  }

  @Test
  fun youAndSettingsScreen_authorizedDisplaysAccountAndSignOut() {
    var signedOut = 0
    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(authState = AuthUiState.Authorized(demoAccount())),
          appVersionCode = 1,
          appVersionName = "1.0",
          onStartGoogleSignIn = {},
          onCancelGoogleSignIn = {},
          onSignOut = { signedOut++ },
          onShowMessage = {},
          onPairTv = {},
          onToggleHideShorts = {},
          onToggleSponsorBlock = {},
          onToggleDeArrow = {},
          onToggleRyd = {},
          onSelectMaxQuality = {},
          onCheckUpdates = { _, _ -> },
          onOpenDiagnostics = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auth_authorized_account").assertIsDisplayed()
    composeTestRule.onNodeWithText("Test User").assertIsDisplayed()
    composeTestRule.onNodeWithText("test@example.com").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sign_out_button").performClick()
    assertEquals(1, signedOut)
  }

  @Test
  fun youAndSettingsScreen_failedAuthShowsRetryWithoutManualInput() {
    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(authState = AuthUiState.Failed("Upstream auth unreachable")),
          appVersionCode = 1,
          appVersionName = "1.0",
          onStartGoogleSignIn = {},
          onCancelGoogleSignIn = {},
          onSignOut = {},
          onShowMessage = {},
          onPairTv = {},
          onToggleHideShorts = {},
          onToggleSponsorBlock = {},
          onToggleDeArrow = {},
          onToggleRyd = {},
          onSelectMaxQuality = {},
          onCheckUpdates = { _, _ -> },
          onOpenDiagnostics = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("oauth_client_id_input").assertDoesNotExist()
    composeTestRule.onNodeWithText("Upstream auth unreachable").assertIsDisplayed()
    composeTestRule.onNodeWithTag("retry_google_auth_button").assertIsDisplayed()
  }
}
