package com.example

import com.example.ui.state.LocalMediaItem
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import io.github.aleixrodriala.newtube.services.downloads.DownloadEntry
import io.github.aleixrodriala.newtube.services.downloads.DownloadStatus
import io.github.aleixrodriala.newtube.services.downloads.OfflineDownloadStore
import io.github.aleixrodriala.newtube.services.playback.PictureInPictureHelper
import io.github.aleixrodriala.newtube.services.playback.PlaybackUiState
import io.github.aleixrodriala.newtube.services.playback.SponsorBlockSkipController
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part3ServicesTest {

  private data class TestSponsorSegment(
    private val mCategory: String,
    private val mAction: String,
    private val mStartMs: Long,
    private val mEndMs: Long,
  ) : SponsorSegment {
    override fun getStartMs(): Long = mStartMs
    override fun getEndMs(): Long = mEndMs
    override fun getCategory(): String = mCategory
    override fun getAction(): String = mAction
  }

  @Test
  fun sponsorSkipController_skipsOncePerSegmentAndResetsOnNewVideo() {
    val controller = SponsorBlockSkipController()
    val seg = TestSponsorSegment("sponsor", "skip", 10_000L, 30_000L)
    controller.loadSegments("abc123def45", listOf(seg))

    val firstHit = controller.checkPositionForSkip(15_000L, enabled = true)
    assertNotNull(firstHit)
    assertEquals(30_000L, firstHit!!.endMs)

    // Must not loop on same segment.
    assertNull(controller.checkPositionForSkip(16_000L, enabled = true))

    // Resetting for a new video allows skipping again.
    controller.loadSegments("xyz987uvw65", listOf(seg))
    assertNotNull(controller.checkPositionForSkip(12_000L, enabled = true))
  }

  @Test
  fun pipHelper_clampsAspectRatioWithinAndroidBounds() {
    val (wideW, wideH) = PictureInPictureHelper.clampAspectRatio(500, 100)
    assertTrue(wideW.toFloat() / wideH.toFloat() <= 2.39f)

    val (tallW, tallH) = PictureInPictureHelper.clampAspectRatio(100, 500)
    assertTrue(tallW.toFloat() / tallH.toFloat() >= 0.41f)

    assertEquals(16 to 9, PictureInPictureHelper.clampAspectRatio(0, 0))
  }

  @Test
  fun playbackUiState_prefersDeArrowTitleAndComputesProgress() {
    val item = LocalMediaItem("abc123def45", "Clickbait Title", "Author", mDurationMs = 100_000L)
    val state = PlaybackUiState(
      currentItem = item,
      queue = listOf(item),
      currentIndex = 0,
      positionMs = 25_000L,
      durationMs = 100_000L,
      deArrowTitleOverride = "Clean Title",
    )
    assertEquals("Clean Title", state.displayTitle)
    assertEquals(0.25f, state.progressFraction, 0.001f)
    assertFalse(state.hasNext)
    assertFalse(state.hasPrevious)
  }

  @Test
  fun offlineDownloadStore_persistsAndReloadsEntries() {
    val tempFile = Files.createTempFile("downloads_manifest", ".json").toFile()
    try {
      val store = OfflineDownloadStore(tempFile)
      val entries = listOf(
        DownloadEntry(
          videoId = "abc123def45",
          title = "Offline Video",
          author = "Channel",
          qualityLabel = "1080p",
          isAudioOnly = false,
          localPath = "/tmp/offline.mp4",
          downloadedBytes = 1024L,
          totalBytes = 2048L,
          status = DownloadStatus.COMPLETED,
        ),
      )
      store.saveAll(entries)
      val reloaded = store.loadAll()
      assertEquals(1, reloaded.size)
      assertEquals("Offline Video", reloaded[0].title)
      assertEquals(DownloadStatus.COMPLETED, reloaded[0].status)
      assertEquals(0.5f, reloaded[0].progressFraction, 0.001f)
    } finally {
      tempFile.delete()
    }
  }

  @Test
  fun tvPairingClient_normalizesFormatsAndParsesScreen() {
    assertEquals("123456789012", TvRemotePairingClient.normalizePairingCode("123-456-789-012"))
    assertEquals("123-456-789-012", TvRemotePairingClient.formatPairingCode("123456789012"))
    assertNull(TvRemotePairingClient.normalizePairingCode("12345"))

    val json = """{"screen":{"screenId":"scr_1","loungeToken":"tok_abc","name":"Living Room TV"}}"""
    val device = TvRemotePairingClient.parsePairedDevice(json)
    assertEquals("scr_1", device.screenId)
    assertEquals("tok_abc", device.loungeToken)
    assertEquals("Living Room TV", device.deviceName)
  }
}
