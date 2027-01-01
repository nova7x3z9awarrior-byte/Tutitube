package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.WatchPlayerOverlay
import com.example.ui.state.StreamResolutionState
import com.example.ui.theme.NewTubeTheme
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.PlayabilityStatus
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient
import com.liskovsoft.youtubeapi.service.YouTubeMediaItemService
import com.liskovsoft.youtubeapi.service.internal.InnerTubePlayerClient
import com.liskovsoft.youtubeapi.service.internal.SignatureCipherParser
import io.github.aleixrodriala.newtube.services.playback.PlaybackUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackResolutionTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private data class CapturedCall(
    val url: String,
    val body: String?,
    val headers: Map<String, String>,
  )

  private fun demoMediaItem(): MediaItem = MediaItem(
    "dQw4w9WgXcQ",
    "Sanitized Test Video",
    "Test Channel",
    "UCtest000000",
    "https://example.invalid/thumb.jpg",
    180_000L,
    1_000L,
    "1 day ago",
    MediaItem.TYPE_VIDEO,
    false,
  )

  private fun directMuxedFixture(): String = """
    {
      "playabilityStatus": { "status": "OK" },
      "videoDetails": {
        "title": "Direct Muxed Sample",
        "author": "Sample Author",
        "shortDescription": "Sanitized fixture",
        "lengthSeconds": "180",
        "isLiveContent": false
      },
      "streamingData": {
        "formats": [
          {
            "itag": 18,
            "url": "https://example.invalid/videoplayback?itag=18&id=sanitized360",
            "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
            "width": 640,
            "height": 360,
            "bitrate": 500000
          },
          {
            "itag": 22,
            "url": "https://example.invalid/videoplayback?itag=22&id=sanitized720",
            "mimeType": "video/mp4; codecs=\"avc1.64001F, mp4a.40.2\"",
            "width": 1280,
            "height": 720,
            "bitrate": 1500000
          }
        ],
        "adaptiveFormats": [
          {
            "itag": 140,
            "url": "https://example.invalid/videoplayback?itag=140&id=sanitizedAudio",
            "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
            "bitrate": 128000
          }
        ]
      }
    }
  """.trimIndent()

  private fun hlsDashFixture(): String = """
    {
      "playabilityStatus": { "status": "OK" },
      "videoDetails": {
        "title": "HLS Sample",
        "author": "Sample Author",
        "lengthSeconds": "600",
        "isLiveContent": false
      },
      "streamingData": {
        "hlsManifestUrl": "https://example.invalid/manifest/hls_playlist.m3u8",
        "dashManifestUrl": "https://example.invalid/manifest/dash.mpd",
        "adaptiveFormats": [
          {
            "itag": 251,
            "url": "https://example.invalid/videoplayback?itag=251&id=sanitizedOpus",
            "mimeType": "audio/webm; codecs=\"opus\"",
            "bitrate": 160000
          }
        ]
      }
    }
  """.trimIndent()

  private fun cipherOnlyFixture(): String = """
    {
      "playabilityStatus": { "status": "OK" },
      "videoDetails": {
        "title": "Cipher Protected Sample",
        "author": "Sample Author",
        "lengthSeconds": "240",
        "isLiveContent": false
      },
      "streamingData": {
        "formats": [
          {
            "itag": 18,
            "signatureCipher": "s=SAN_OBF_SIG&sp=sig&url=https%3A%2F%2Fexample.invalid%2Fvideoplayback%3Fitag%3D18%26n%3DSAN_N_TOKEN",
            "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
            "width": 640,
            "height": 360,
            "bitrate": 450000
          }
        ],
        "adaptiveFormats": [
          {
            "itag": 137,
            "cipher": "s=SAN_LEGACY_SIG&sp=signature&url=https%3A%2F%2Fexample.invalid%2Fvideoplayback%3Fitag%3D137",
            "mimeType": "video/mp4; codecs=\"avc1.640028\"",
            "width": 1920,
            "height": 1080,
            "bitrate": 3200000
          }
        ]
      }
    }
  """.trimIndent()

  private fun missingStreamingDataFixture(): String = """
    {
      "playabilityStatus": { "status": "OK" },
      "videoDetails": {
        "title": "Missing Streaming Data",
        "author": "Sample Author",
        "lengthSeconds": "120"
      }
    }
  """.trimIndent()

  private fun audioOnlyOnlyFixture(): String = """
    {
      "playabilityStatus": { "status": "OK" },
      "videoDetails": {
        "title": "Audio Only Response",
        "author": "Sample Author",
        "lengthSeconds": "120"
      },
      "streamingData": {
        "adaptiveFormats": [
          {
            "itag": 140,
            "url": "https://example.invalid/videoplayback?itag=140&id=onlyAudio",
            "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
            "bitrate": 128000
          }
        ]
      }
    }
  """.trimIndent()

  private fun playabilityFixture(status: String, reason: String): String = """
    {
      "playabilityStatus": {
        "status": "$status",
        "reason": "$reason"
      }
    }
  """.trimIndent()

  @Test
  fun parseDirectMuxedFormats_honorsQualityCapAndAudioOnly() {
    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", directMuxedFixture(), "ANDROID_VR", null)

    assertTrue(info.playabilityStatus.isPlayable)
    assertTrue(info.hasPlayableDirectStream())
    assertFalse(info.hasCipheredOnlyFormats())
    assertEquals(0, info.cipheredFormatCount)

    assertEquals(
      "https://example.invalid/videoplayback?itag=18&id=sanitized360",
      info.selectPlayableStreamUrl(360, false),
    )
    assertEquals(
      "https://example.invalid/videoplayback?itag=22&id=sanitized720",
      info.selectPlayableStreamUrl(720, false),
    )
    assertEquals(
      "https://example.invalid/videoplayback?itag=22&id=sanitized720",
      info.selectPlayableStreamUrl(1080, false),
    )
    assertEquals(
      "https://example.invalid/videoplayback?itag=140&id=sanitizedAudio",
      info.selectPlayableStreamUrl(720, true),
    )
  }

  @Test
  fun parseHlsAndDashManifest_prefersHlsForVideoAndAudioForAudioOnly() {
    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", hlsDashFixture(), "IOS", null)

    assertTrue(info.hasPlayableDirectStream())
    assertEquals(
      "https://example.invalid/manifest/hls_playlist.m3u8",
      info.selectPlayableStreamUrl(1080, false),
    )
    assertEquals(
      "https://example.invalid/videoplayback?itag=251&id=sanitizedOpus",
      info.selectPlayableStreamUrl(1080, true),
    )
  }

  @Test
  fun parseCipherOnlyFormats_neverExposesUnresolvedUrls() {
    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", cipherOnlyFixture(), "WEB", null)

    assertFalse(info.hasPlayableDirectStream())
    assertTrue(info.hasCipheredOnlyFormats())
    assertEquals(2, info.cipheredFormatCount)
    assertTrue(info.hasNParamInFormats())
    assertTrue(info.adaptiveUrls.isEmpty())
    assertNull(info.selectPlayableStreamUrl(1080, false))
    assertNull(info.selectPlayableStreamUrl(1080, true))
    assertTrue(info.formats.all { it.directUrl.isEmpty() && it.isCiphered })
  }

  @Test
  fun signatureDeciphererHook_resolvesCipherAndTransformsNParam() {
    val decipherer = object : SignatureCipherParser.SignatureDecipherer {
      override fun decipherSignature(obfuscatedSig: String): String = obfuscatedSig.reversed()
      override fun transformNParam(nValue: String): String = "TRANSFORMED_$nValue"
    }

    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", cipherOnlyFixture(), "WEB", decipherer)

    assertTrue(info.hasPlayableDirectStream())
    assertEquals(0, info.cipheredFormatCount)
    val selected = info.selectPlayableStreamUrl(360, false)
    assertNotNull(selected)
    assertTrue(selected!!.contains("sig=${"SAN_OBF_SIG".reversed()}"))
    assertTrue(selected.contains("n=TRANSFORMED_SAN_N_TOKEN"))
  }

  @Test
  fun missingStreamingData_reportsNoPlayableStreams() {
    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", missingStreamingDataFixture(), "ANDROID_VR", null)

    assertTrue(info.playabilityStatus.isPlayable)
    assertFalse(info.hasPlayableDirectStream())
    assertFalse(info.hasCipheredOnlyFormats())
    assertNull(info.selectPlayableStreamUrl(1080, false))
  }

  @Test
  fun multiClientFallback_skipsCipheredAndAudioOnlyClientsAndSucceedsOnNextClientWithHeaders() {
    val calls = mutableListOf<CapturedCall>()
    val responses = ArrayDeque(
      listOf(
        ServiceHttpClient.Response(200, cipherOnlyFixture()),
        ServiceHttpClient.Response(200, audioOnlyOnlyFixture()),
        ServiceHttpClient.Response(200, hlsDashFixture()),
      ),
    )
    val client = ServiceHttpClient { _, url, _, body, headers ->
      calls.add(CapturedCall(url, body, headers))
      responses.removeFirst()
    }
    val service = YouTubeMediaItemService(
      client,
      listOf(InnerTubePlayerClient.ANDROID_VR, InnerTubePlayerClient.ANDROID, InnerTubePlayerClient.IOS),
    )
    service.setVisitorDataProvider { "SAN_VISITOR_ID" }

    val info = service.getFormatInfo("dQw4w9WgXcQ")

    assertEquals(3, calls.size)
    assertEquals("IOS", info.clientUsed)
    assertTrue(info.hasPlayableDirectStream())
    assertEquals("https://example.invalid/manifest/hls_playlist.m3u8", info.selectPlayableStreamUrl(1080, false))
    assertEquals("28", calls[0].headers["X-YouTube-Client-Name"])
    assertEquals("3", calls[1].headers["X-YouTube-Client-Name"])
    assertEquals("5", calls[2].headers["X-YouTube-Client-Name"])
    assertEquals("SAN_VISITOR_ID", calls[2].headers["X-Goog-Visitor-Id"])
    assertEquals("https://www.youtube.com", calls[2].headers["Origin"])
    assertTrue(calls[2].body!!.contains("\"contentCheckOk\":true"))
    assertTrue(calls[2].body!!.contains("\"racyCheckOk\":true"))
  }

  @Test
  fun playabilityStatusClassification_distinguishesRestrictionsAndStopsEarlyOnHardUnavailable() {
    val unavailable = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("UNPLAYABLE", "This video has been removed by the uploader"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.UNAVAILABLE, unavailable.playabilityStatus.kind)

    val region = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("UNPLAYABLE", "The uploader has not made this video available in your country"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.REGION_RESTRICTED, region.playabilityStatus.kind)

    val age = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("LOGIN_REQUIRED", "Sign in to confirm your age"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.AGE_RESTRICTED, age.playabilityStatus.kind)

    val blocked = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("LOGIN_REQUIRED", "Sign in to confirm you're not a bot"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.TEMPORARILY_BLOCKED, blocked.playabilityStatus.kind)

    val login = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("LOGIN_REQUIRED", "Members-only content"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.LOGIN_REQUIRED, login.playabilityStatus.kind)

    val offline = YouTubeMediaItemService.parseFormatInfo(
      "dQw4w9WgXcQ",
      playabilityFixture("LIVE_STREAM_OFFLINE", "This live event will begin soon"),
      "ANDROID_VR",
      null,
    )
    assertEquals(PlayabilityStatus.Kind.LIVE_STREAM_OFFLINE, offline.playabilityStatus.kind)

    // Verify fallback stops after 1 call on terminal UNAVAILABLE status
    var callCount = 0
    val httpClient = ServiceHttpClient { _, _, _, _, _ ->
      callCount++
      ServiceHttpClient.Response(200, playabilityFixture("UNPLAYABLE", "Video unavailable"))
    }
    val service = YouTubeMediaItemService(
      httpClient,
      listOf(InnerTubePlayerClient.ANDROID_VR, InnerTubePlayerClient.IOS),
    )
    val resolved = service.getFormatInfo("dQw4w9WgXcQ")
    assertEquals(1, callCount)
    assertEquals(PlayabilityStatus.Kind.UNAVAILABLE, resolved.playabilityStatus.kind)
  }

  @Test
  fun watchPlayerOverlay_showsResolvingSpinnerWithoutStaticError() {
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = demoMediaItem()),
          streamState = StreamResolutionState.Resolving,
          maxQualityHeight = 1080,
          isAudioOnlyMode = false,
          dislikeData = null,
          player = null,
          onMinimize = {},
          onClose = {},
          onRetry = {},
          onTogglePlayPause = {},
          onSeekBy = {},
          onSelectSpeed = {},
          onSelectQuality = {},
          onToggleAudioOnly = {},
          onToggleRepeat = {},
          onEnterPip = {},
          onSaveVideo = {},
          onSaveAudio = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stream_resolving_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithText("Resolving stream…").assertIsDisplayed()
    composeTestRule.onNodeWithText("Direct stream URL unavailable from unsigned InnerTube response").assertDoesNotExist()
  }

  @Test
  fun watchPlayerOverlay_showsDistinctCipherUnavailableAndErrorOverlaysWithRetry() {
    var retried = 0
    val item = demoMediaItem()
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = item),
          streamState = StreamResolutionState.CipherRequired(cipherCount = 4, hasNParam = true, clientUsed = "WEB"),
          maxQualityHeight = 720,
          isAudioOnlyMode = false,
          dislikeData = null,
          player = null,
          onMinimize = {},
          onClose = {},
          onRetry = { retried++ },
          onTogglePlayPause = {},
          onSeekBy = {},
          onSelectSpeed = {},
          onSelectQuality = {},
          onToggleAudioOnly = {},
          onToggleRepeat = {},
          onEnterPip = {},
          onSaveVideo = {},
          onSaveAudio = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stream_cipher_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("Signature decipherer required").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stream_retry_button").performClick()
    assertEquals(1, retried)
  }

  @Test
  fun watchPlayerOverlay_showsRegionRestrictedOverlay() {
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = demoMediaItem()),
          streamState = StreamResolutionState.Unavailable(
            kind = PlayabilityStatus.Kind.REGION_RESTRICTED,
            reason = "Not available in your country",
          ),
          maxQualityHeight = 1080,
          isAudioOnlyMode = false,
          dislikeData = null,
          player = null,
          onMinimize = {},
          onClose = {},
          onRetry = {},
          onTogglePlayPause = {},
          onSeekBy = {},
          onSelectSpeed = {},
          onSelectQuality = {},
          onToggleAudioOnly = {},
          onToggleRepeat = {},
          onEnterPip = {},
          onSaveVideo = {},
          onSaveAudio = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stream_unavailable_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("Not available in your region").assertIsDisplayed()
    composeTestRule.onNodeWithText("Not available in your country").assertIsDisplayed()
  }

  @Test
  fun watchPlayerOverlay_showsErrorOverlay() {
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = demoMediaItem()),
          streamState = StreamResolutionState.Error("InnerTube player HTTP 429 (ANDROID_VR)"),
          maxQualityHeight = 1080,
          isAudioOnlyMode = false,
          dislikeData = null,
          player = null,
          onMinimize = {},
          onClose = {},
          onRetry = {},
          onTogglePlayPause = {},
          onSeekBy = {},
          onSelectSpeed = {},
          onSelectQuality = {},
          onToggleAudioOnly = {},
          onToggleRepeat = {},
          onEnterPip = {},
          onSaveVideo = {},
          onSaveAudio = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stream_error_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("Playback stream error").assertIsDisplayed()
    composeTestRule.onNodeWithText("InnerTube player HTTP 429 (ANDROID_VR)").assertIsDisplayed()
  }
}
