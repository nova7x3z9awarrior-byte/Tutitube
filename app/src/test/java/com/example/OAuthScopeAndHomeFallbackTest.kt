package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OAuthScopeAndHomeFallbackTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun demoAccount(): Account = object : Account {
    override fun getId(): Int = 42
    override fun getName(): String = "Demo Viewer"
    override fun getEmail(): String = "viewer@example.com"
    override fun getAvatarImageUrl(): String = ""
    override fun isSelected(): Boolean = true
    override fun isEmpty(): Boolean = false
  }

  @Test
  fun insufficientScopeAndHttp401_classifyAsAuthErrors() {
    val http403 = IllegalStateException("YouTube HTTP 403: Request had insufficient authentication scopes.")
    val http401 = IllegalStateException("HTTP 401 Unauthorized")

    assertEquals(FeedErrorKind.AUTH, http403.classifyFeedError())
    assertEquals(FeedErrorKind.AUTH, http401.classifyFeedError())
  }

  @Test
  fun videoFeedList_reauthError_showsReauthorizeAndBrowseAnonymous_withoutTriggeringRetry() {
    var retryClicked = 0
    var reauthClicked = 0
    var browseAnonClicked = 0

    composeTestRule.setContent {
      NewTubeTheme {
        VideoFeedList(
          feedState = FeedState.Error(
            message = "YouTube access permission expired. Reauthorize your Google account.",
            kind = FeedErrorKind.AUTH,
            httpStatusCode = 403,
            requiresReauth = true,
          ),
          emptyIcon = Icons.Outlined.Subscriptions,
          emptyTitle = "No subscriptions",
          emptyDesc = "Empty",
          onRetry = { retryClicked++ },
          onReauthorize = { reauthClicked++ },
          onBrowseAnonymous = { browseAnonClicked++ },
          onVideoClick = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("feed_error_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reauthorize_action_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("browse_without_signin_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(0, retryClicked)
    assertEquals(1, reauthClicked)
    assertEquals(1, browseAnonClicked)
  }

  @Test
  fun videoFeedList_successWithReauthBanner_displaysBannerAndTriggersReauthorize() {
    var reauthClicked = 0
    val sample = LocalMediaItem("bannerVid01", "Public Video", "Public Channel", mDurationMs = 180_000L, mPublishedText = "1d ago")

    composeTestRule.setContent {
      NewTubeTheme {
        VideoFeedList(
          feedState = FeedState.Success(items = listOf(sample)),
          emptyIcon = Icons.Outlined.Home,
          emptyTitle = "No videos",
          emptyDesc = "Empty",
          onRetry = {},
          onReauthorize = { reauthClicked++ },
          reauthBannerMessage = "Showing public Home videos. Reauthorize to restore personalized feeds.",
          onVideoClick = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_reauth_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_reauth_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, reauthClicked)
  }

  @Test
  fun youAndSettingsScreen_reauthRequired_preservesAccountInfo_andProvidesReauthorizeButton() {
    var reauthClicked = 0
    var signOutClicked = 0

    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(
            authState = AuthUiState.ReauthorizationRequired(
              account = demoAccount(),
              reason = "Google did not grant YouTube access permission.",
            ),
          ),
          appVersionCode = 1,
          appVersionName = "1.0",
          onStartGoogleSignIn = { reauthClicked++ },
          onCancelGoogleSignIn = {},
          onSignOut = { signOutClicked++ },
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
    composeTestRule.onNodeWithTag("auth_reauth_account").assertIsDisplayed()
    composeTestRule.onNodeWithText("Demo Viewer").assertIsDisplayed()
    composeTestRule.onNodeWithText("viewer@example.com").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_reauth_notice").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reauthorize_google_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("sign_out_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, reauthClicked)
    assertEquals(1, signOutClicked)
  }
}
