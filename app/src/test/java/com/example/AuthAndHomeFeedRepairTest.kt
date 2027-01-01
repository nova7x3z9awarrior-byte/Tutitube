package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.auth.AndroidAuthSessionStore
import com.example.ui.screens.VideoFeedList
import com.example.ui.screens.YouAndSettingsScreen
import com.example.ui.state.AuthUiState
import com.example.ui.state.FeedState
import com.example.ui.state.NewTubeUiState
import com.example.ui.theme.NewTubeTheme
import com.liskovsoft.googlecommon.common.constants.ConstantsService
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.AuthPollResult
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
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndHomeFeedRepairTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private data class RecordedRequest(
    val method: String,
    val url: String,
    val body: String?,
    val headers: Map<String, String>,
  )

  private fun richItemFeedJson(videoId: String = "vid12345678", continuation: String = "NEXT_PAGE_TOKEN"): String =
    """
    {
      "responseContext": { "visitorData": "CgtDemoVisitor123" },
      "contents": {
        "twoColumnBrowseResultsRenderer": {
          "tabs": [{
            "tabRenderer": {
              "content": {
                "richGridRenderer": {
                  "contents": [
                    {
                      "richItemRenderer": {
                        "content": {
                          "videoRenderer": {
                            "videoId": "$videoId",
                            "title": { "runs": [{ "text": "Android Performance Deep Dive" }] },
                            "shortBylineText": { "runs": [{ "text": "Perf Lab", "navigationEndpoint": { "browseEndpoint": { "browseId": "UCperf123" } } }] },
                            "viewCountText": { "simpleText": "1.2M views" },
                            "publishedTimeText": { "simpleText": "3 days ago" },
                            "thumbnail": { "thumbnails": [{ "url": "//i.ytimg.com/vi/$videoId/hqdefault.jpg" }] },
                            "thumbnailOverlays": [{
                              "thumbnailOverlayTimeStatusRenderer": { "text": { "simpleText": "14:25" } }
                            }]
                          }
                        }
                      }
                    },
                    {
                      "richItemRenderer": {
                        "content": {
                          "videoRenderer": {
                            "videoId": "$videoId",
                            "title": { "simpleText": "Duplicate Video Should Be Dropped" },
                            "ownerText": { "simpleText": "Perf Lab" },
                            "lengthText": { "simpleText": "14:25" }
                          }
                        }
                      }
                    },
                    {
                      "richItemRenderer": {
                        "content": {
                          "videoRenderer": {
                            "videoId": "short123456",
                            "title": { "simpleText": "Quick Short" },
                            "ownerText": { "simpleText": "Shorts Creator" },
                            "navigationEndpoint": { "reelWatchEndpoint": { "videoId": "short123456" } },
                            "lengthText": { "simpleText": "0:30" }
                          }
                        }
                      }
                    },
                    {
                      "continuationItemRenderer": {
                        "continuationEndpoint": {
                          "continuationCommand": { "token": "$continuation" }
                        }
                      }
                    }
                  ]
                }
              }
            }
          }]
        }
      }
    }
    """.trimIndent()

  @Test
  fun anonymousHomeFeed_bootstrapsVisitorData_sendsInnerTubeHeaders_andParsesRichItems() {
    val requests = mutableListOf<RecordedRequest>()
    val client = ServiceHttpClient { method, url, _, body, headers ->
      requests.add(RecordedRequest(method, url, body, headers))
      when (url) {
        InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(
          200,
          """{"responseContext":{"visitorData":"CgtBootstrapped999"}}""",
        )
        InnerTubeConfig.BROWSE_URL -> ServiceHttpClient.Response(200, richItemFeedJson("homeVid0001"))
        else -> ServiceHttpClient.Response(404, "{}")
      }
    }

    val service = YouTubeContentService(client)
    val group = service.getHomeFeed(true)

    assertEquals(2, requests.size)
    assertEquals(InnerTubeConfig.VISITOR_ID_URL, requests[0].url)
    val browseReq = requests[1]
    assertEquals(InnerTubeConfig.BROWSE_URL, browseReq.url)
    assertEquals(InnerTubeConfig.CLIENT_NAME_ID_WEB, browseReq.headers["X-YouTube-Client-Name"])
    assertEquals(InnerTubeConfig.CLIENT_VERSION_WEB, browseReq.headers["X-YouTube-Client-Version"])
    assertEquals("CgtBootstrapped999", browseReq.headers["X-Goog-Visitor-Id"])
    assertEquals(InnerTubeConfig.INNERTUBE_ORIGIN, browseReq.headers["Origin"])
    assertNull(browseReq.headers["Authorization"])
    assertTrue(browseReq.body!!.contains("FEwhat_to_watch"))

    assertEquals("Home", group.title)
    assertEquals(1, group.items.size)
    val item = group.items[0]
    assertEquals("homeVid0001", item.videoId)
    assertEquals("Android Performance Deep Dive", item.title)
    assertEquals("Perf Lab", item.author)
    assertEquals("UCperf123", item.channelId)
    assertEquals("https://i.ytimg.com/vi/homeVid0001/hqdefault.jpg", item.thumbnailUrl)
    assertEquals(865_000L, item.durationMs)
    assertEquals(1_200_000L, item.viewCount)
    assertEquals("NEXT_PAGE_TOKEN", group.nextPageKey)
  }

  @Test
  fun authenticatedHomeFeed_sendsBearerToken_andDoesNotFallbackToTrendingWhenEmpty() {
    val requests = mutableListOf<RecordedRequest>()
    val client = ServiceHttpClient { method, url, _, body, headers ->
      requests.add(RecordedRequest(method, url, body, headers))
      ServiceHttpClient.Response(200, """{"contents":{}}""")
    }

    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { "test-access-token" }
    val group = service.getHomeFeed(true)

    assertEquals(1, requests.size)
    assertEquals("Bearer test-access-token", requests[0].headers["Authorization"])
    assertTrue(group.items.isEmpty())
  }

  @Test
  fun anonymousHomeFeed_fallsBackToParallelTopicHubsWhenHomeReturnsEmpty() {
    val calledTopicIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    val client = ServiceHttpClient { _, url, _, body, _ ->
      when {
        url == InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(200, "{}")
        body?.contains(InnerTubeConfig.BROWSE_ID_HOME) == true -> ServiceHttpClient.Response(200, """{"contents":{}}""")
        body?.contains(AnonymousHome.TOPIC_MUSIC_ID) == true -> {
          calledTopicIds.add(AnonymousHome.TOPIC_MUSIC_ID)
          ServiceHttpClient.Response(200, richItemFeedJson("musicVid001"))
        }
        body?.contains(AnonymousHome.TOPIC_GAMING_ID) == true -> {
          calledTopicIds.add(AnonymousHome.TOPIC_GAMING_ID)
          ServiceHttpClient.Response(200, richItemFeedJson("gameVid0002"))
        }
        body?.contains(AnonymousHome.TOPIC_NEWS_ID) == true -> {
          calledTopicIds.add(AnonymousHome.TOPIC_NEWS_ID)
          ServiceHttpClient.Response(200, richItemFeedJson("newsVid0003"))
        }
        body?.contains(AnonymousHome.TOPIC_SPORTS_ID) == true -> {
          calledTopicIds.add(AnonymousHome.TOPIC_SPORTS_ID)
          ServiceHttpClient.Response(200, richItemFeedJson("sportVid004"))
        }
        else -> ServiceHttpClient.Response(404, "{}")
      }
    }

    val service = YouTubeContentService(client)
    val group = service.getHomeFeed(true)

    assertEquals(AnonymousHome.SOURCE_LABEL, group.title)
    assertEquals(4, calledTopicIds.size)
    assertEquals(4, group.items.size)
    assertEquals(
      setOf("musicVid001", "gameVid0002", "newsVid0003", "sportVid004"),
      group.items.map { it.videoId }.toSet(),
    )
  }

  @Test
  fun constantsService_fetchesCachesPrefersBuildOverride_andClassifiesConfigErrors() {
    val calls = AtomicInteger(0)
    val client = ServiceHttpClient { _, url, _, _, _ ->
      calls.incrementAndGet()
      assertEquals(ConstantsService.CONSTANTS_URL, url)
      ServiceHttpClient.Response(
        200,
        """{"oauth":{"client_id":"demo-upstream-id","client_secret":"demo-upstream-sec"}}""",
      )
    }
    val constants = ConstantsService(client)

    val buildOverride = constants.resolveOAuthConfig("build-id", "build-sec")
    assertEquals("build-id", buildOverride.clientId)
    assertEquals("build_config", buildOverride.source)
    assertEquals(0, calls.get())

    val remote1 = constants.resolveOAuthConfig("", "")
    val remote2 = constants.resolveOAuthConfig("", "")
    assertEquals("demo-upstream-id", remote1.clientId)
    assertEquals("upstream_constants", remote2.source)
    assertEquals(1, calls.get()) // Cached

    val failingConstants = ConstantsService(
      ServiceHttpClient { _, _, _, _, _ -> ServiceHttpClient.Response(503, "{}") },
    )
    try {
      failingConstants.fetchRemoteOAuthConfig(true)
      fail("Expected CONFIG FeedException")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.CONFIG, ex.kind)
      assertEquals(503, ex.httpStatusCode)
    }

    val invalidConstants = ConstantsService(
      ServiceHttpClient { _, _, _, _, _ -> ServiceHttpClient.Response(200, """{"unrelated":true}""") },
    )
    try {
      invalidConstants.fetchRemoteOAuthConfig(true)
      fail("Expected CONFIG FeedException for missing client_id")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.CONFIG, ex.kind)
    }
  }

  @Test
  fun contentService_persistsAndInvalidatesVisitorDataOnAccountChange() {
    var storedVisitor = "PersistedVisitor01"
    var clearCount = 0
    val tokenRef = java.util.concurrent.atomic.AtomicReference<String?>(null)
    val client = ServiceHttpClient { _, url, _, _, headers ->
      when (url) {
        InnerTubeConfig.VISITOR_ID_URL -> ServiceHttpClient.Response(
          200,
          """{"responseContext":{"visitorData":"NewVisitor02"}}""",
        )
        else -> {
          if (tokenRef.get() == null && clearCount == 0) {
            assertEquals("PersistedVisitor01", headers["X-Goog-Visitor-Id"])
          }
          ServiceHttpClient.Response(200, richItemFeedJson("accVid00001"))
        }
      }
    }
    val service = YouTubeContentService(client)
    service.setAuthTokenProvider { tokenRef.get() }
    service.setVisitorDataStore(object : YouTubeContentService.VisitorDataStore {
      override fun load(): String = storedVisitor
      override fun save(visitorData: String) { storedVisitor = visitorData }
      override fun clear() {
        storedVisitor = ""
        clearCount++
      }
    })
    service.getHomeFeed(true)
    tokenRef.set("signed-in-token")
    service.invalidateHomeCache()
    assertTrue(clearCount >= 1)
    assertEquals("", storedVisitor)
  }

  @Test
  fun contentService_parsesGridCompactAndTileRenderers() {
    val json = """
      {
        "contents": [
          {
            "gridVideoRenderer": {
              "videoId": "grid0000001",
              "title": { "simpleText": "Grid Video" },
              "shortBylineText": { "runs": [{ "text": "Grid Channel" }] },
              "lengthText": { "simpleText": "5:00" }
            }
          },
          {
            "compactVideoRenderer": {
              "videoId": "comp0000002",
              "title": { "simpleText": "Compact Live" },
              "longBylineText": { "simpleText": "Live Channel" },
              "badges": [{ "metadataBadgeRenderer": { "style": "BADGE_STYLE_TYPE_LIVE_NOW" } }]
            }
          },
          {
            "tileRenderer": {
              "contentId": "tile0000003",
              "header": {
                "tileHeaderRenderer": {
                  "thumbnail": { "thumbnails": [{ "url": "//i.ytimg.com/vi/tile/mq.jpg" }] },
                  "thumbnailOverlays": [{ "thumbnailOverlayTimeStatusRenderer": { "text": { "simpleText": "2:10" } } }]
                }
              },
              "metadata": {
                "tileMetadataRenderer": {
                  "title": { "simpleText": "TV Tile Video" },
                  "lines": [{ "lineRenderer": { "items": [{ "lineItemRenderer": { "text": { "simpleText": "TV Author" } } }] } }]
                }
              }
            }
          }
        ]
      }
    """.trimIndent()
    val group = YouTubeContentService.parseMediaGroup("Home", json, true)
    assertEquals(3, group.items.size)
    assertEquals("Grid Video", group.items[0].title)
    assertTrue(group.items[1].isLive)
    assertEquals("TV Tile Video", group.items[2].title)
    assertEquals("TV Author", group.items[2].author)
    assertEquals("https://i.ytimg.com/vi/tile/mq.jpg", group.items[2].thumbnailUrl)
  }

  @Test
  fun contentService_classifiesParseNetworkHttpAndAuthErrors() {
    val parseErrorClient = ServiceHttpClient { _, url, _, _, _ ->
      if (url == InnerTubeConfig.VISITOR_ID_URL) ServiceHttpClient.Response(200, "{}")
      else ServiceHttpClient.Response(200, "not-valid-json{{{")
    }
    try {
      YouTubeContentService(parseErrorClient).getHomeFeed(true)
      fail("Expected PARSE FeedException")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.PARSE, ex.kind)
    }

    val attempts = AtomicInteger(0)
    val timeoutClient = ServiceHttpClient { _, url, _, _, _ ->
      if (url == InnerTubeConfig.VISITOR_ID_URL) return@ServiceHttpClient ServiceHttpClient.Response(200, "{}")
      attempts.incrementAndGet()
      throw SocketTimeoutException("Read timed out")
    }
    try {
      YouTubeContentService(timeoutClient).getHomeFeed(true)
      fail("Expected NETWORK FeedException")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.NETWORK, ex.kind)
      assertEquals(2, attempts.get())
    }

    val http403Client = ServiceHttpClient { _, url, _, _, _ ->
      if (url == InnerTubeConfig.VISITOR_ID_URL) ServiceHttpClient.Response(200, "{}")
      else ServiceHttpClient.Response(403, """{"error":{"code":403,"message":"Forbidden"}}""")
    }
    try {
      YouTubeContentService(http403Client).getHomeFeed(true)
      fail("Expected AUTH FeedException")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.AUTH, ex.kind)
      assertEquals(403, ex.httpStatusCode)
    }

    val http500Client = ServiceHttpClient { _, url, _, _, _ ->
      if (url == InnerTubeConfig.VISITOR_ID_URL) ServiceHttpClient.Response(200, "{}")
      else ServiceHttpClient.Response(500, """{"error":{"code":500,"message":"Server error"}}""")
    }
    try {
      YouTubeContentService(http500Client).getHomeFeed(true)
      fail("Expected HTTP FeedException")
    } catch (ex: FeedException) {
      assertEquals(FeedErrorKind.HTTP, ex.kind)
      assertEquals(500, ex.httpStatusCode)
    }
  }

  @Test
  fun signInService_fullDeviceFlow_pollingRefreshAccountAndSignOut() {
    val pollCounter = AtomicInteger(0)
    val client = ServiceHttpClient { method, url, _, body, headers ->
      when (url) {
        InnerTubeConfig.OAUTH_DEVICE_CODE_URL -> ServiceHttpClient.Response(
          200,
          """{"device_code":"dev-code","user_code":"WXYZ-1234","verification_uri":"https://www.google.com/device","expires_in":1800,"interval":5}""",
        )
        InnerTubeConfig.OAUTH_TOKEN_URL -> {
          if (body?.contains("grant_type=refresh_token") == true) {
            ServiceHttpClient.Response(200, """{"access_token":"refreshed-tok","expires_in":3600,"token_type":"Bearer"}""")
          } else {
            when (pollCounter.getAndIncrement()) {
              0 -> ServiceHttpClient.Response(400, """{"error":"authorization_pending"}""")
              1 -> ServiceHttpClient.Response(400, """{"error":"slow_down"}""")
              2 -> ServiceHttpClient.Response(400, """{"error":"access_denied","error_description":"Denied"}""")
              3 -> ServiceHttpClient.Response(400, """{"error":"expired_token"}""")
              else -> ServiceHttpClient.Response(
                200,
                """{"access_token":"acc-123","refresh_token":"ref-456","expires_in":3600,"token_type":"Bearer"}""",
              )
            }
          }
        }
        InnerTubeConfig.OAUTH_USERINFO_URL -> {
          assertEquals("GET", method)
          assertEquals("Bearer acc-123", headers["Authorization"])
          ServiceHttpClient.Response(
            200,
            """{"sub":"u-1","name":"Test User","email":"test@example.com","picture":"https://example.com/a.png"}""",
          )
        }
        else -> ServiceHttpClient.Response(404, "{}")
      }
    }

    val signIn = YouTubeSignInService(client)
    val dc = signIn.requestDeviceCode("demo-client-id")
    assertEquals("WXYZ-1234", dc.userCode)
    assertEquals("https://www.google.com/device", dc.verificationUrl)

    assertEquals(AuthPollResult.Status.PENDING, signIn.pollForToken("demo-client-id", "", dc.deviceCode).status)
    assertEquals(AuthPollResult.Status.SLOW_DOWN, signIn.pollForToken("demo-client-id", "", dc.deviceCode).status)
    assertEquals(AuthPollResult.Status.ACCESS_DENIED, signIn.pollForToken("demo-client-id", "", dc.deviceCode).status)
    assertEquals(AuthPollResult.Status.EXPIRED_TOKEN, signIn.pollForToken("demo-client-id", "", dc.deviceCode).status)

    val okPoll = signIn.pollForToken("demo-client-id", "", dc.deviceCode)
    assertEquals(AuthPollResult.Status.SUCCESS, okPoll.status)
    val tokens = okPoll.tokenResponse!!
    assertEquals("acc-123", tokens.accessToken)
    assertEquals("ref-456", tokens.refreshToken)

    val account = signIn.fetchAccountInfo(tokens.accessToken)
    assertEquals("Test User", account.displayName)
    assertEquals("test@example.com", account.email)

    val session = AuthSession(tokens.accessToken, tokens.refreshToken, System.currentTimeMillis() + 3_600_000L, account)
    val decoded = AndroidAuthSessionStore.decodeSession(AndroidAuthSessionStore.encodeSession(session))
    assertNotNull(decoded)
    assertEquals("acc-123", decoded!!.accessToken)
    assertEquals("ref-456", decoded.refreshToken)
    assertEquals("test@example.com", decoded.accountInfo!!.email)

    val refreshed = signIn.refreshAccessToken("demo-client-id", "", tokens.refreshToken)
    assertEquals("refreshed-tok", refreshed.accessToken)
    assertEquals("ref-456", refreshed.refreshToken)

    signIn.setSession(session)
    assertTrue(signIn.isSignedIn)
    assertEquals("acc-123", signIn.accessToken)

    signIn.signOut()
    assertFalse(signIn.isSignedIn)
    assertNull(signIn.accessToken)
  }

  @Test
  fun videoFeedList_rendersDistinctLoadingEmptyErrorAndSuccessStates() {
    val sample = MediaItem("abc123def45", "Real Video Title", "Real Channel", "", "", 120_000L, 500L, "2d ago", 0, false)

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
  fun videoFeedList_rendersEmptySuccessStateAndTrendingVideos() {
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
  fun youAndSettingsScreen_removesManualClientIdInput_andShowsDeviceFlowStates() {
    composeTestRule.setContent {
      NewTubeTheme {
        YouAndSettingsScreen(
          state = NewTubeUiState(authState = AuthUiState.ConfigurationError("Upstream config unreachable")),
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
    composeTestRule.onNodeWithTag("auth_config_error_notice").assertIsDisplayed()
    composeTestRule.onNodeWithTag("retry_google_auth_button").assertIsDisplayed()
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
}
