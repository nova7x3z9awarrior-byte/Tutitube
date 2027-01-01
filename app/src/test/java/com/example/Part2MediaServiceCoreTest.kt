package com.example

import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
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
class Part2MediaServiceCoreTest {

  @Test
  fun serviceManagerSingleton_wiresAllUpstreamServices() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = GlobalPreferences.instance(context)
    assertNotNull(prefs)

    val service = YouTubeServiceManager.instance()
    assertNotNull(service.signInService)
    assertNotNull(service.remoteControlService)
    assertNotNull(service.castSenderService)
    assertNotNull(service.contentService)
    assertNotNull(service.mediaItemService)
    assertNotNull(service.liveChatService)
    assertNotNull(service.commentsService)
    assertNotNull(service.notificationsService)
    assertNotNull(service.channelGroupService)
  }

  @Test
  fun upstreamInterfaces_exposeExpectedConstants() {
    assertEquals(0, MediaItem.TYPE_VIDEO)
    assertEquals(1, MediaItem.TYPE_MUSIC)
    assertEquals(2, MediaItem.TYPE_CHANNEL)
    assertEquals(3, MediaItem.TYPE_PLAYLIST)

    assertEquals(0, MediaGroup.TYPE_HOME)
    assertEquals(4, MediaGroup.TYPE_SUBSCRIPTIONS)
    assertEquals(14, MediaGroup.TYPE_TRENDING)

    assertEquals("sponsor", SponsorSegment.CATEGORY_SPONSOR)
    assertEquals("skip", SponsorSegment.ACTION_SKIP)
  }

  @Test
  fun signInService_startsSignedOutWhenNoAccountPersisted() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    GlobalPreferences.instance(context)
    val signIn = YouTubeServiceManager.instance().signInService
    val debugInfo = signIn.printDebugInfo()
    assertNotNull(debugInfo)
    assertTrue(debugInfo.contains("name="))
    assertTrue(debugInfo.contains("header="))
    assertTrue(debugInfo.contains("token="))
    if (signIn.selectedAccount == null) {
      assertFalse(signIn.isSigned)
    }
  }
}
