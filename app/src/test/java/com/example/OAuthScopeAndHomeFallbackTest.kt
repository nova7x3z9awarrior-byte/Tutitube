package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.auth.AndroidAuthSessionStore
import com.example.ui.screens.VideoFeedList
import com.example.ui.screens.YouAndSettingsScreen
import com.example.ui.state.AuthUiState
import com.example.ui.state.FeedState
import com.example.ui.state.NewTubeUiState
import com.example.ui.theme.NewTubeTheme
import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.AuthSession
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind
import com.liskovsoft.mediaserviceinterfaces.data.FeedException
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.browse.v2.AnonymousHome
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient
import com.liskovsoft.youtubeapi.service.YouTubeContentService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OAuthScopeAndHomeFallbackTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private data class RecordedRequest(
    val url: String,
    val body: String?,
    val headers: Map<String, String>,
  )

  private fun homeFeedJson(videoId: String, title: String = "Public Home Video"): String =
    """
    {
      "responseContext": { "visitorData": "CgtSanitizedVisitor01" },
      "contents": {
        "twoColumnBrowseResultsRenderer": {
          "tabs": [{
            "tabRenderer": {
              "content": {
                "richGridRenderer": {
                  "contents": [{
                    "richItemRenderer": {
                      "content": {
                        "videoRenderer": {
                          "videoId": "$videoId",
                          "title": { "simpleText": "$title" },
                          "ownerText": { "simpleText": "Example Channel" },
                          "lengthText": { "simpleText": "8:15" }
                        }
                      }
                    }
                  }]
                }
              }
            }
          }]
        }
      }
    }
    """.trimIndent()

  private fun insufficientScope403Json(): String =
    """
    {
      "error": {
        "code": 403,
        "message": "Request had insufficient authentication scopes.",
        "status": "PERMISSION_DENIED",
        "details": [{
          "@type": "type.googleapis.com/google.rpc.ErrorInfo",
          "reason": "ACCESS_TOKEN_SCOPE_INSUFFICIENT"
        }]
      }
    }
    """.trimIndent()

  private fun demoAccount(): AccountInfo =
    AccountInfo("sub-demo-01", "Demo Viewer", "viewer@example.com", "")

  @Test
  fun validAuthorization_acceptsYouTubeScope_andUsesTvClientWithBearerHeader() {
    val requests = mutableListOf<RecordedRequest>()
    val client = ServiceHttpClient { _, url, _, body, headers ->
      requests.add(RecordedRequest(url, body, headers))
      ServiceHttpClient.Response(200, homeFeedJson("authVid0001"))
    }

    val tokens = YouTubeSignInService.parseTokenResponse(
      """{"access_token":"sanitized-valid-token","refresh_token":"sanitized-refresh-token","expires_in":3600,"token_type":"Bearer","scope":"https://www.googleapis.com/auth/youtube openid email profile"}"""
    )
    val session = AuthSession(
      tokens.accessToken,
      tokens.refreshToken,
      System.currentTimeMillis() + 3_600_000L,
      demoAccount(),
      tokens.scope,
      false,
    )
    assertFalse(session.isScopeExplicitlyInsufficient)
    assertTrue(AuthSession.hasYouTubeScope(session.grantedScope))

    val signIn = YouTubeSignInService(client)
    signIn.setSession(session)
    assertTrue(signIn.isSignedIn)
    assertTrue(signIn.hasRequiredYouTubeScope())
    assertFalse(signIn.isReauthRequired)
    assertEquals("sanitized-valid-token", signIn.accessToken)

    val content = YouTubeContentService(client)
    content.setAuthTokenProvider { signIn.accessToken }
    val group = content.getHomeFeed(true)

    assertEquals(1, requests.size)
    assertEquals(InnerTubeConfig.BROWSE_URL, requests[0].url)
    assertEquals("Bearer sanitized-valid-token", requests[0].headers["Authorization"])
    assertEquals(InnerTubeConfig.CLIENT_NAME_ID_TVHTML5, requests[0].headers["X-YouTube-Client-Name"])
    assertEquals(InnerTubeConfig.CLIENT_VERSION_TVHTML5, requests[0].headers["X-YouTube-Client-Version"])
    assertTrue(requests[0].body!!.contains(InnerTubeConfig.CLIENT_NAME_TVHTML5))
    assertEquals(1, group.items.size)
    assertEquals("authVid0001", group.items[0].videoId)
  }

  @Test
  fun insufficientScopeAtIssuance_blocksTokenUsage_preservesAccountInfo_andRoundTripsEncryptedStore() {
    val tokens = YouTubeSignInService.parseTokenResponse(
      """{"access_token":"sanitized-narrow-token","refresh_token":"sanitized-narrow-refresh","expires_in":3600,"token_type":"Bearer","scope":"openid email profile"}"""
    )
    val issuedSession = AuthSession(
      tokens.accessToken,
      tokens.refreshToken,
      System.currentTimeMillis() + 3_600_000L,
      demoAccount(),
      tokens.scope,
      false,
    )
    assertTrue(issuedSession.isScopeExplicitlyInsufficient)
    assertFalse(AuthSession.hasYouTubeScope(issuedSession.grantedScope))

    val signIn = YouTubeSignInService(ServiceHttpClient { _, _, _, _, _ -> ServiceHttpClient.Response(200, "{}") })
    signIn.setSession(issuedSession)
    assertFalse(signIn.isSignedIn)
    assertFalse(signIn.hasRequiredYouTubeScope())
    assertTrue(signIn.isReauthRequired)
    assertNull(signIn.accessToken)
    assertEquals("viewer@example.com", signIn.selectedAccount!!.email)

    val reauthSession = issuedSession.asReauthRequired("openid email profile")
    assertTrue(reauthSession.isReauthRequired)
    assertEquals("", reauthSession.accessToken)
    assertEquals("", reauthSession.refreshToken)
    assertEquals("openid email profile", reauthSession.grantedScope)
    assertEquals("Demo Viewer", reauthSession.accountInfo!!.displayName)
    assertEquals("viewer@example.com", reauthSession.accountInfo!!.email)

    val decoded = AndroidAuthSessionStore.decodeSession(AndroidAuthSessionStore.encodeSession(reauthSession))
    assertNotNull(decoded)
    assertTrue(decoded!!.isReauthRequired)
    assertEquals("", decoded.accessToken)
    assertEquals("", decoded.refreshToken)
    assertEquals("openid email profile", decoded.grantedScope)
    assertEquals("viewer@example.com", decoded.accountInfo!!.email)
  }

  @Test
  fun authenticatedHomeHttp403InsufficientScopes_notifiesListener_clearsVisitorData_andFallsBackToAnonymousWebHome() {
    val requests = mutableListOf<RecordedRequest>()
    val tokenRef = AtomicReference<String?>("sanitized-bad-scope-token")
    val insufficientCallbackCount = AtomicInteger(0)
    val visitorClearedCount = AtomicInteger(0)
    var storedVisitor = "StaleAuthVisitor99"

    val client = ServiceHttpClient { _, url, _, body, headers ->
      requests.add(RecordedRequest(url, body, headers))
      when {
        url == InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(
          200,
          """{"responseContext":{"visitorData":"FreshAnonVisitor01"}}""",
        )
        url == InnerTubeConfig.BROWSE_URL && headers["Authorization"] != null -> {
          ServiceHttpClient.Response(403, insufficientScope403Json())
        }
        url == InnerTubeConfig.BROWSE_URL && body?.contains(InnerTubeConfig.BROWSE_ID_HOME) == true -> {
          ServiceHttpClient.Response(200, homeFeedJson("anonHomeVid01", "Anonymous Fallback Video"))
        }
        url == InnerTubeConfig.BROWSE_URL && body?.contains(AnonymousHome.TOPIC_MUSIC_ID) == true -> {
          ServiceHttpClient.Response(200, homeFeedJson("musicFallback01"))
        }
        else -> ServiceHttpClient.Response(200, """{"contents":{}}""")
      }
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { tokenRef.get() }
    service.setVisitorDataStore(object : YouTubeContentService.VisitorDataStore {
      override fun load(): String = storedVisitor
      override fun save(visitorData: String) { storedVisitor = visitorData }
      override fun clear() {
        storedVisitor = ""
        visitorClearedCount.incrementAndGet()
      }
    })
    service.setAuthFailureListener(object : ContentService.AuthFailureListener {
      override fun onInsufficientScopes(endpoint: String, reason: String) {
        assertEquals(InnerTubeConfig.BROWSE_ID_HOME, endpoint)
        assertTrue(reason.contains("insufficient authentication scopes", ignoreCase = true))
        insufficientCallbackCount.incrementAndGet()
        tokenRef.set(null)
      }

      override fun onUnauthorized(endpoint: String, reason: String) {
        fail("Unexpected onUnauthorized callback")
      }
    })

    val group = service.getHomeFeed(true)

    assertEquals(1, insufficientCallbackCount.get())
    assertTrue(visitorClearedCount.get() >= 1)
    assertEquals(1, group.items.size)
    assertEquals("anonHomeVid01", group.items[0].videoId)

    val authReq = requests[0]
    assertEquals("Bearer sanitized-bad-scope-token", authReq.headers["Authorization"])
    assertEquals(InnerTubeConfig.CLIENT_NAME_ID_TVHTML5, authReq.headers["X-YouTube-Client-Name"])

    val anonBrowseReq = requests.last { it.url == InnerTubeConfig.BROWSE_URL }
    assertNull(anonBrowseReq.headers["Authorization"])
    assertEquals(InnerTubeConfig.CLIENT_NAME_ID_WEB, anonBrowseReq.headers["X-YouTube-Client-Name"])
    assertEquals("FreshAnonVisitor01", anonBrowseReq.headers["X-Goog-Visitor-Id"])
  }

  @Test
  fun insufficientScope_subscriptionsFailsFastWithoutSendingBadToken() {
    val networkCalls = AtomicInteger(0)
    val client = ServiceHttpClient { _, _, _, _, _ ->
      networkCalls.incrementAndGet()
      ServiceHttpClient.Response(200, "{}")
    }
    val signIn = YouTubeSignInService(client)
    signIn.setSession(
      AuthSession("sanitized-bad-tok", "sanitized-ref", System.currentTimeMillis() + 3_600_000L, demoAccount(), "openid email", false),
    )

    val content = YouTubeContentService(client)
    content.setAuthTokenProvider { signIn.accessToken }

    try {
      content.getSubscriptionsFeed(true)
      fail("Expected FeedException for insufficient scope")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.AUTH, ex.kind)
      assertEquals(403, ex.httpStatusCode)
      assertTrue(ex.isInsufficientScope)
      assertEquals("ACCESS_TOKEN_SCOPE_INSUFFICIENT", ex.errorReason)
    }
    assertEquals(0, networkCalls.get())
  }

  @Test
  fun http401OnAuthenticatedHome_refreshesOnceAndRetriesWithNewToken() {
    val refreshCalls = AtomicInteger(0)
    val browseHeaders = mutableListOf<Map<String, String>>()
    val client = ServiceHttpClient { _, url, _, _, headers ->
      if (url == InnerTubeConfig.BROWSE_URL) {
        browseHeaders.add(headers)
        if (headers["Authorization"] == "Bearer sanitized-expired-tok") {
          return@ServiceHttpClient ServiceHttpClient.Response(401, """{"error":{"code":401,"message":"Invalid Credentials"}}""")
        }
        if (headers["Authorization"] == "Bearer sanitized-refreshed-tok") {
          return@ServiceHttpClient ServiceHttpClient.Response(200, homeFeedJson("refreshedVid01"))
        }
      }
      ServiceHttpClient.Response(404, "{}")
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { "sanitized-expired-tok" }
    service.setTokenRefreshHandler {
      refreshCalls.incrementAndGet()
      "sanitized-refreshed-tok"
    }

    val group = service.getHomeFeed(true)
    assertEquals(1, refreshCalls.get())
    assertEquals(2, browseHeaders.size)
    assertEquals("Bearer sanitized-expired-tok", browseHeaders[0]["Authorization"])
    assertEquals("Bearer sanitized-refreshed-tok", browseHeaders[1]["Authorization"])
    assertEquals("refreshedVid01", group.items[0].videoId)
  }

  @Test
  fun http401OnAuthenticatedHome_whenRefreshFails_notifiesUnauthorizedAndFallsBackAnonymouslyWithoutLooping() {
    val refreshCalls = AtomicInteger(0)
    val unauthorizedCalls = AtomicInteger(0)
    val tokenRef = AtomicReference<String?>("sanitized-expired-tok")
    val client = ServiceHttpClient { _, url, _, _, headers ->
      when {
        url == InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(200, "{}")
        url == InnerTubeConfig.BROWSE_URL && headers["Authorization"] != null -> {
          ServiceHttpClient.Response(401, """{"error":{"code":401,"message":"Token expired"}}""")
        }
        url == InnerTubeConfig.BROWSE_URL -> ServiceHttpClient.Response(200, homeFeedJson("anonAfter401"))
        else -> ServiceHttpClient.Response(404, "{}")
      }
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { tokenRef.get() }
    service.setTokenRefreshHandler {
      refreshCalls.incrementAndGet()
      null
    }
    service.setAuthFailureListener(object : ContentService.AuthFailureListener {
      override fun onInsufficientScopes(endpoint: String, reason: String) {
        fail("Expected onUnauthorized, not onInsufficientScopes")
      }

      override fun onUnauthorized(endpoint: String, reason: String) {
        unauthorizedCalls.incrementAndGet()
        tokenRef.set(null)
      }
    })

    val group = service.getHomeFeed(true)
    assertEquals(1, refreshCalls.get())
    assertEquals(1, unauthorizedCalls.get())
    assertEquals("anonAfter401", group.items[0].videoId)
  }

  @Test
  fun http401OnAuthenticatedHome_whenRefreshStillLacksScope_notifiesInsufficientScopesAndFallsBackAnonymously() {
    val insufficientCalls = AtomicInteger(0)
    val client = ServiceHttpClient { _, url, _, _, headers ->
      when {
        url == InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(200, "{}")
        url == InnerTubeConfig.BROWSE_URL && headers["Authorization"] == "Bearer sanitized-old-tok" -> {
          ServiceHttpClient.Response(401, """{"error":{"code":401,"message":"Token expired"}}""")
        }
        url == InnerTubeConfig.BROWSE_URL && headers["Authorization"] == "Bearer sanitized-narrow-tok" -> {
          ServiceHttpClient.Response(403, insufficientScope403Json())
        }
        url == InnerTubeConfig.BROWSE_URL -> ServiceHttpClient.Response(200, homeFeedJson("anonAfterRetry403"))
        else -> ServiceHttpClient.Response(404, "{}")
      }
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { "sanitized-old-tok" }
    service.setTokenRefreshHandler { "sanitized-narrow-tok" }
    service.setAuthFailureListener(object : ContentService.AuthFailureListener {
      override fun onInsufficientScopes(endpoint: String, reason: String) {
        insufficientCalls.incrementAndGet()
      }

      override fun onUnauthorized(endpoint: String, reason: String) {
        fail("Expected onInsufficientScopes after narrowed retry")
      }
    })

    val group = service.getHomeFeed(true)
    assertEquals(1, insufficientCalls.get())
    assertEquals("anonAfterRetry403", group.items[0].videoId)
  }

  @Test
  fun tokenRefreshScopeRules_omittedScopeRetainsPrevious_narrowedScopeMarksReauthRequired() {
    val initialSession = AuthSession(
      "sanitized-old-access",
      "sanitized-refresh",
      System.currentTimeMillis() - 10_000L,
      demoAccount(),
      AuthSession.SCOPE_YOUTUBE + " openid email",
      false,
    )

    val retained = initialSession.withRefreshedToken(
      "sanitized-new-access",
      "",
      System.currentTimeMillis() + 3_600_000L,
      "",
    )
    assertFalse(retained.isReauthRequired)
    assertEquals("sanitized-new-access", retained.accessToken)
    assertEquals("sanitized-refresh", retained.refreshToken)
    assertEquals(AuthSession.SCOPE_YOUTUBE + " openid email", retained.grantedScope)

    val downgraded = initialSession.withRefreshedToken(
      "sanitized-downgraded-access",
      "sanitized-new-refresh",
      System.currentTimeMillis() + 3_600_000L,
      "openid email",
    )
    assertTrue(downgraded.isReauthRequired)
    assertEquals("", downgraded.accessToken)
    assertEquals("", downgraded.refreshToken)
    assertEquals("openid email", downgraded.grantedScope)
    assertEquals("viewer@example.com", downgraded.accountInfo!!.email)

    val refreshHttpClient = ServiceHttpClient { _, url, _, _, _ ->
      assertEquals(InnerTubeConfig.OAUTH_TOKEN_URL, url)
      ServiceHttpClient.Response(
        200,
        """{"access_token":"sanitized-ref-ok","expires_in":3600,"token_type":"Bearer"}""",
      )
    }
    val signIn = YouTubeSignInService(refreshHttpClient)
    val refreshed = signIn.refreshAccessToken(
      "demo-client-id",
      "",
      "sanitized-refresh",
      AuthSession.SCOPE_YOUTUBE_READONLY,
    )
    assertEquals("sanitized-ref-ok", refreshed.accessToken)
    assertEquals("sanitized-refresh", refreshed.refreshToken)
    assertEquals(AuthSession.SCOPE_YOUTUBE_READONLY, refreshed.scope)
  }

  @Test
  fun http401OnSubscriptions_refreshesOnceAndRetriesSuccessfully() {
    val refreshCalls = AtomicInteger(0)
    val client = ServiceHttpClient { _, url, _, _, headers ->
      if (url == InnerTubeConfig.BROWSE_URL) {
        if (headers["Authorization"] == "Bearer sanitized-old-sub-tok") {
          return@ServiceHttpClient ServiceHttpClient.Response(401, """{"error":{"code":401,"message":"Expired"}}""")
        }
        return@ServiceHttpClient ServiceHttpClient.Response(200, homeFeedJson("subVid00001"))
      }
      ServiceHttpClient.Response(404, "{}")
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { "sanitized-old-sub-tok" }
    service.setTokenRefreshHandler {
      refreshCalls.incrementAndGet()
      "sanitized-fresh-sub-tok"
    }

    val subs = service.getSubscriptionsFeed(true)
    assertEquals(1, refreshCalls.get())
    assertEquals("subVid00001", subs.items[0].videoId)
  }

  @Test
  fun anonymousHomeFeed_neverReadsAuthTokenProvider() {
    val tokenReads = AtomicInteger(0)
    val client = ServiceHttpClient { _, url, _, _, headers ->
      if (url == InnerTubeConfig.VISITOR_ID_URL) {
        ServiceHttpClient.Response(200, "{}")
      } else {
        assertNull(headers["Authorization"])
        assertEquals(InnerTubeConfig.CLIENT_NAME_ID_WEB, headers["X-YouTube-Client-Name"])
        ServiceHttpClient.Response(200, homeFeedJson("pureAnon001"))
      }
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider {
      tokenReads.incrementAndGet()
      "should-never-be-read"
    }

    val group = service.getAnonymousHomeFeed(true)
    assertEquals(0, tokenReads.get())
    assertEquals("pureAnon001", group.items[0].videoId)
  }

  @Test
  fun extractApiErrorReason_parsesDetailsErrorsAndStatus() {
    assertEquals("ACCESS_TOKEN_SCOPE_INSUFFICIENT", YouTubeContentService.extractApiErrorReason(insufficientScope403Json()))
    assertEquals(
      "insufficientPermissions",
      YouTubeContentService.extractApiErrorReason("""{"error":{"code":403,"errors":[{"reason":"insufficientPermissions"}]}}"""),
    )
    assertEquals(
      "PERMISSION_DENIED",
      YouTubeContentService.extractApiErrorReason("""{"error":{"code":403,"status":"PERMISSION_DENIED"}}"""),
    )
    assertTrue(
      FeedException.isInsufficientScopeError(403, "ACCESS_TOKEN_SCOPE_INSUFFICIENT", "Forbidden"),
    )
    assertTrue(
      FeedException.isInsufficientScopeError(403, "", "YouTube HTTP 403: Request had insufficient authentication scopes."),
    )
    assertFalse(FeedException.isInsufficientScopeError(403, "", "Forbidden"))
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
    val sample = MediaItem("bannerVid01", "Public Video", "Public Channel", "", "", 180_000L, 1200L, "1d ago", 0, false)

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
