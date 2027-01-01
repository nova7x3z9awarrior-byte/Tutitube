package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.WatchPlayerOverlay
import com.example.ui.state.LocalMediaItem
import com.example.ui.state.PlayabilityKind
import com.example.ui.state.StreamResolutionState
import com.example.ui.state.StreamSelector
import com.example.ui.theme.NewTubeTheme
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import io.github.aleixrodriala.newtube.services.playback.PlaybackUiState
import io.reactivex.rxjava3.core.Observable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackResolutionTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun demoMediaItem(): MediaItem = LocalMediaItem(
    mVideoId = "dQw4w9WgXcQ",
    mTitle = "Sanitized Test Video",
    mAuthor = "Test Channel",
    mChannelId = "UCtest000000",
    mThumbnailUrl = "https://example.invalid/thumb.jpg",
    mDurationMs = 180_000L,
    mPublishedText = "1 day ago",
    mType = MediaItem.TYPE_VIDEO,
    mIsLive = false,
  )

  private data class TestMediaFormat(
    private val mUrl: String,
    private val mMimeType: String,
    private val mITag: String,
    private val mHeight: Int = 0,
    private val mBitrate: String = "0",
  ) : MediaFormat {
    override fun getFormatType(): Int = MediaFormat.FORMAT_TYPE_REGULAR
    override fun getUrl(): String = mUrl
    override fun getMimeType(): String = mMimeType
    override fun getITag(): String = mITag
    override fun isDrc(): Boolean = false
    override fun getClen(): String? = null
    override fun getBitrate(): String = mBitrate
    override fun getProjectionType(): String? = null
    override fun getXtags(): String? = null
    override fun getWidth(): Int = (mHeight * 16) / 9
    override fun getHeight(): Int = mHeight
    override fun getIndex(): String? = null
    override fun getInit(): String? = null
    override fun getFps(): String = "30"
    override fun getLmt(): String? = null
    override fun getQualityLabel(): String = if (mHeight > 0) "${mHeight}p" else "audio"
    override fun getFormat(): String? = null
    override fun isOtf(): Boolean = false
    override fun getOtfInitUrl(): String? = null
    override fun getOtfTemplateUrl(): String? = null
    override fun getLanguage(): String? = null
    override fun getTargetDurationSec(): Int = 0
    override fun getMaxDvrDurationSec(): Int = 0
    override fun getApproxDurationMs(): Int = 180_000
    override fun getQuality(): String? = null
    override fun getSignature(): String? = null
    override fun getAudioSamplingRate(): String? = null
    override fun getSourceUrl(): String? = null
    override fun getSegmentUrlList(): List<String>? = null
    override fun getGlobalSegmentList(): List<String>? = null
    override fun compareTo(other: MediaFormat): Int = height.compareTo(other.height)
  }

  private class TestFormatInfo(
    private val mUrlFormats: List<MediaFormat> = emptyList(),
    private val mAdaptiveFormats: List<MediaFormat> = emptyList(),
    private val mHlsUrl: String? = null,
    private val mDashUrl: String? = null,
    private val mIsLive: Boolean = false,
    private val mHlsVod: Boolean = false,
    private val mIsUnplayable: Boolean = false,
    private val mIsUnknownError: Boolean = false,
    private val mIsBotCheckRequired: Boolean = false,
    private val mPlayabilityReason: String? = null,
    private val mClientName: String = "ANDROID_VR",
  ) : MediaItemFormatInfo {
    override fun getAdaptiveFormats(): List<MediaFormat> = mAdaptiveFormats
    override fun getUrlFormats(): List<MediaFormat> = mUrlFormats
    override fun getSubtitles(): List<MediaSubtitle> = emptyList()
    override fun getHlsManifestUrl(): String? = mHlsUrl
    override fun getDashManifestUrl(): String? = mDashUrl
    override fun getLengthSeconds(): String = "180"
    override fun getTitle(): String = "Sample Stream"
    override fun getAuthor(): String = "Sample Author"
    override fun getViewCount(): String = "1000"
    override fun getDescription(): String = "Demo"
    override fun getVideoId(): String = "dQw4w9WgXcQ"
    override fun getChannelId(): String = "UCtest"
    override fun isLive(): Boolean = mIsLive
    override fun isLiveContent(): Boolean = mIsLive
    override fun containsMedia(): Boolean =
      mUrlFormats.isNotEmpty() || mAdaptiveFormats.isNotEmpty() || !mHlsUrl.isNullOrBlank() || !mDashUrl.isNullOrBlank()
    override fun containsSabrFormats(): Boolean = false
    override fun isHlsVodSelected(): Boolean = mHlsVod
    override fun containsDashFormats(): Boolean = mAdaptiveFormats.isNotEmpty()
    override fun containsHlsUrl(): Boolean = !mHlsUrl.isNullOrBlank()
    override fun containsDashUrl(): Boolean = !mDashUrl.isNullOrBlank()
    override fun containsUrlFormats(): Boolean = mUrlFormats.isNotEmpty()
    override fun hasExtendedHlsFormats(): Boolean = false
    override fun getVolumeLevel(): Float = 1.0f
    override fun createMpdStream(): InputStream = ByteArrayInputStream(ByteArray(0))
    override fun createMpdStreamObservable(): Observable<InputStream> = Observable.empty()
    override fun createUrlList(): List<String> = emptyList()
    override fun createStoryboard(): MediaItemStoryboard? = null
    override fun isUnplayable(): Boolean = mIsUnplayable
    override fun isUnknownError(): Boolean = mIsUnknownError
    override fun isBotCheckRequired(): Boolean = mIsBotCheckRequired
    override fun getPlayabilityReason(): String? = mPlayabilityReason
    override fun isStreamSeekable(): Boolean = !mIsLive
    override fun getStartTimestamp(): String? = null
    override fun getUploadDate(): String? = null
    override fun getStartTimeMs(): Long = 0L
    override fun getStartSegmentNum(): Int = 0
    override fun getSegmentDurationUs(): Int = 0
    override fun getPaidContentText(): String? = null
    override fun getVideoPlaybackUstreamerConfig(): String? = null
    override fun getServerAbrStreamingUrl(): String? = null
    override fun getPoToken(): String? = null
    override fun getVisitorCookie(): String? = null
    override fun getClientInfo(): MediaItemFormatInfo.ClientInfo = object : MediaItemFormatInfo.ClientInfo {
      override fun getClientName(): String = mClientName
      override fun getClientVersion(): String = "1.0"
      override fun getOsName(): String = "Android"
      override fun getOsVersion(): String = "15"
    }
    override fun isSynced(): Boolean = false
    override fun isAuth(): Boolean = false
    override fun getEventId(): String? = null
    override fun getVisitorMonitoringData(): String? = null
    override fun getOfParam(): String? = null
    override fun getClickTrackingParams(): String? = null
    override fun setClickTrackingParams(clickTrackingParams: String?) {}
    override fun isCacheActual(): Boolean = true
    override fun sync(formatInfo: MediaItemFormatInfo?) {}
  }

  @Test
  fun streamSelector_honorsQualityCapAndAudioOnly() {
    val info = TestFormatInfo(
      mUrlFormats = listOf(
        TestMediaFormat("https://example.invalid/videoplayback?itag=18", "video/mp4", "18", 360, "500000"),
        TestMediaFormat("https://example.invalid/videoplayback?itag=22", "video/mp4", "22", 720, "1500000"),
      ),
      mAdaptiveFormats = listOf(
        TestMediaFormat("https://example.invalid/videoplayback?itag=140", "audio/mp4", "140", 0, "128000"),
        TestMediaFormat("https://example.invalid/videoplayback?itag=251", "audio/webm", "251", 0, "160000"),
      ),
    )

    assertEquals(PlayabilityKind.OK, StreamSelector.classifyPlayability(info).first)
    assertEquals(
      "https://example.invalid/videoplayback?itag=18",
      StreamSelector.selectBest(info, maxQualityHeight = 360, audioOnly = false)?.url,
    )
    assertEquals(
      "https://example.invalid/videoplayback?itag=22",
      StreamSelector.selectBest(info, maxQualityHeight = 720, audioOnly = false)?.url,
    )
    val audio = StreamSelector.selectBest(info, maxQualityHeight = 720, audioOnly = true)
    assertNotNull(audio)
    assertTrue(audio!!.isAudioOnly)
    assertEquals("https://example.invalid/videoplayback?itag=251", audio.url)
  }

  @Test
  fun streamSelector_prefersHlsForLiveOrHlsVodAndFiltersNonHttpsUrls() {
    val hlsVodInfo = TestFormatInfo(
      mHlsUrl = "https://example.invalid/manifest/hls_playlist.m3u8",
      mDashUrl = "https://example.invalid/manifest/dash.mpd",
      mAdaptiveFormats = listOf(
        TestMediaFormat("https://example.invalid/videoplayback?itag=251", "audio/webm", "251", 0, "160000"),
      ),
      mHlsVod = true,
      mClientName = "IOS",
    )

    val selectedVideo = StreamSelector.selectBest(hlsVodInfo, maxQualityHeight = 1080, audioOnly = false)
    assertEquals("https://example.invalid/manifest/hls_playlist.m3u8", selectedVideo?.url)
    assertEquals("IOS", selectedVideo?.clientUsed)

    val selectedAudio = StreamSelector.selectBest(hlsVodInfo, maxQualityHeight = 1080, audioOnly = true)
    assertEquals("https://example.invalid/videoplayback?itag=251", selectedAudio?.url)

    val insecureOnly = TestFormatInfo(
      mUrlFormats = listOf(TestMediaFormat("http://insecure.invalid/v.mp4", "video/mp4", "18", 360, "500000")),
    )
    assertNull(StreamSelector.selectBest(insecureOnly, maxQualityHeight = 1080, audioOnly = false))
  }

  @Test
  fun streamSelector_classifiesPlayabilityRestrictions() {
    val unavailable = TestFormatInfo(mIsUnplayable = true, mPlayabilityReason = "This video has been removed by the uploader")
    assertEquals(PlayabilityKind.UNPLAYABLE, StreamSelector.classifyPlayability(unavailable).first)

    val region = TestFormatInfo(mIsUnplayable = true, mPlayabilityReason = "The uploader has not made this video available in your country")
    assertEquals(PlayabilityKind.REGION_RESTRICTED, StreamSelector.classifyPlayability(region).first)

    val age = TestFormatInfo(mIsUnplayable = true, mPlayabilityReason = "Sign in to confirm your age")
    assertEquals(PlayabilityKind.AGE_RESTRICTED, StreamSelector.classifyPlayability(age).first)

    val blocked = TestFormatInfo(mIsBotCheckRequired = true, mPlayabilityReason = "Sign in to confirm you're not a bot")
    assertEquals(PlayabilityKind.TEMPORARILY_BLOCKED, StreamSelector.classifyPlayability(blocked).first)

    val login = TestFormatInfo(mIsUnplayable = true, mPlayabilityReason = "Members-only content")
    assertEquals(PlayabilityKind.LOGIN_REQUIRED, StreamSelector.classifyPlayability(login).first)

    val offline = TestFormatInfo(mIsUnplayable = true, mPlayabilityReason = "This live event will begin soon")
    assertEquals(PlayabilityKind.LIVE_STREAM_OFFLINE, StreamSelector.classifyPlayability(offline).first)

    val genericError = TestFormatInfo(mIsUnknownError = true, mPlayabilityReason = "")
    assertEquals(PlayabilityKind.ERROR, StreamSelector.classifyPlayability(genericError).first)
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
  fun watchPlayerOverlay_showsReadyAudioOnlyAndClientBadges() {
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = demoMediaItem()),
          streamState = StreamResolutionState.Ready(
            streamUrl = "https://example.invalid/audio.webm",
            clientUsed = "ANDROID_VR",
            qualityLabel = "Audio",
            isAudioOnly = true,
          ),
          maxQualityHeight = 720,
          isAudioOnlyMode = true,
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
    composeTestRule.onNodeWithTag("stream_audio_only_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stream_client_badge").assertIsDisplayed()
  }

  @Test
  fun watchPlayerOverlay_showsRegionRestrictedOverlay() {
    composeTestRule.setContent {
      NewTubeTheme {
        WatchPlayerOverlay(
          playback = PlaybackUiState(currentItem = demoMediaItem()),
          streamState = StreamResolutionState.Unavailable(
            kind = PlayabilityKind.REGION_RESTRICTED,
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
  fun watchPlayerOverlay_showsErrorOverlayAndTriggersRetry() {
    var retried = 0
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
    composeTestRule.onNodeWithTag("stream_error_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("Playback stream error").assertIsDisplayed()
    composeTestRule.onNodeWithText("InnerTube player HTTP 429 (ANDROID_VR)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stream_retry_button").performClick()
    assertEquals(1, retried)
  }
}
