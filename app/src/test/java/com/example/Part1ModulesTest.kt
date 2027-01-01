package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.appupdatechecker.UpdateCheckHelper
import com.example.ui.state.FormatHelpers
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.github.vkay94.dtpv.DoubleTapConfig
import com.github.vkay94.dtpv.DoubleTapGestureState
import com.liskovsoft.appupdatechecker2.AppUpdateChecker
import com.liskovsoft.sharedutils.helpers.Helpers
import com.r0adkll.slidr.SlidrDismissCalculator
import com.r0adkll.slidr.model.SlidrConfig
import io.github.aleixrodriala.sabr.SabrFormatSelector
import io.github.aleixrodriala.sabr.SabrStreamFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part1ModulesTest {

  @Test
  fun helpers_formatAndSanitize() {
    assertEquals("0:00", FormatHelpers.formatDurationMs(0L))
    assertEquals("1:02:03", FormatHelpers.formatDurationMs(3_723_000L))
    assertEquals("1.5K", FormatHelpers.formatCompactCount(1_500L))
    assertEquals(
      "dQw4w9WgXcQ",
      FormatHelpers.sanitizeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=12s"),
    )
    assertTrue(Helpers.matchSubstr("youtube.com", "*.com"))
    assertTrue(Helpers.equals("abc", "abc"))
    assertFalse(Helpers.equals("abc", "def"))
  }

  @Test
  fun updateChecker_statusAndUpstreamClassAvailable() {
    val checker = AppUpdateChecker(ApplicationProvider.getApplicationContext(), null)
    assertNotNull(checker)
    val status = UpdateCheckHelper.formatStatus(1, "1.0.0")
    assertTrue(status.contains("1.0.0"))
    assertTrue(status.contains("1"))
  }

  @Test
  fun doubleTap_accumulatesWithinWindow() {
    val state = DoubleTapGestureState(DoubleTapConfig(10_000, 700L, 0.25f))
    assertEquals(10_000, state.onTap(0.9f, 1_000L))
    assertEquals(20_000, state.onTap(0.9f, 1_300L))
    assertEquals(-10_000, state.onTap(0.1f, 1_600L))
    assertEquals(0, state.onTap(0.5f, 1_800L))
  }

  @Test
  fun slidr_calculatesDismissAndScrim() {
    val config = SlidrConfig()
    assertTrue(SlidrDismissCalculator.shouldDismiss(400f, 1000f, 0f, config))
    assertFalse(SlidrDismissCalculator.shouldDismiss(100f, 1000f, 100f, config))
    assertEquals(0.4f, SlidrDismissCalculator.computeScrimAlpha(500f, 1000f, config), 0.01f)
  }

  @Test
  fun sabr_selectsBestVideoWithinCapAndBestAudio() {
    val formats = listOf(
      SabrStreamFormat(134, "video/mp4", 640, 360, 30, 650_000, false, true),
      SabrStreamFormat(298, "video/mp4", 1280, 720, 60, 2_200_000, false, true),
      SabrStreamFormat(299, "video/mp4", 1920, 1080, 60, 4_500_000, false, true),
      SabrStreamFormat(140, "audio/mp4", 0, 0, 0, 128_000, true, true),
      SabrStreamFormat(251, "audio/webm", 0, 0, 0, 160_000, true, true),
    )
    val video720 = SabrFormatSelector.selectBestVideo(formats, 720)
    assertNotNull(video720)
    assertEquals(298, video720!!.itag)
    val bestAudio = SabrFormatSelector.selectBestAudio(formats)
    assertNotNull(bestAudio)
    assertEquals(251, bestAudio!!.itag)
  }

  @Test
  fun storageHelper_formatsSizes() {
    assertEquals("512 B", StoragePathHelper.formatBytes(512L))
    assertEquals("1.5 MB", StoragePathHelper.formatBytes(1_572_864L))
  }
}
