package com.example

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.block.SponsorBlockServiceImpl
import com.liskovsoft.youtubeapi.cache.SimpleLruCache
import com.liskovsoft.youtubeapi.dearrow.DeArrowServiceImpl
import com.liskovsoft.youtubeapi.dislike.ReturnYouTubeDislikeServiceImpl
import com.liskovsoft.youtubeapi.service.YouTubeContentService
import com.liskovsoft.youtubeapi.service.YouTubeMediaItemService
import com.liskovsoft.youtubeapi.service.YouTubeMediaService
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part2MediaServiceCoreTest {

  @Test
  fun sponsorBlock_parsesSegmentsAndMatchesActivePosition() {
    val json = """
      [
        {
          "UUID": "seg-1",
          "category": "sponsor",
          "actionType": "skip",
          "segment": [12.5, 45.0],
          "votes": 7,
          "locked": 1
        }
      ]
    """.trimIndent()
    val segments = SponsorBlockServiceImpl.parseSegments(json)
    assertEquals(1, segments.size)
    assertEquals(12_500L, segments[0].startMs)
    assertEquals(45_000L, segments[0].endMs)
    assertTrue(segments[0].isLocked)
    assertNotNull(SponsorBlockServiceImpl.findActiveSegment(segments, 20_000L))
    assertNull(SponsorBlockServiceImpl.findActiveSegment(segments, 50_000L))
  }

  @Test
  fun deArrow_parsesBestVotedTitleAndBuildsThumbnailUrl() {
    val json = """
      {
        "title": {
          "lock": false,
          "titles": [
            { "title": "Older title", "votes": 2 },
            { "title": "Clean community title", "votes": 14 }
          ]
        },
        "randomTime": 18.25
      }
    """.trimIndent()
    val branding = DeArrowServiceImpl.parseBranding("dQw4w9WgXcQ", json)
    assertNotNull(branding)
    assertEquals("Clean community title", branding!!.suggestedTitle)
    assertTrue(branding.hasTitleOverride())
    assertTrue(branding.thumbnailUrl.contains("dearrow-thumb.ajay.app"))
    assertTrue(branding.thumbnailUrl.contains("18.25"))
  }

  @Test
  fun ryd_parsesVoteCounts() {
    val json = """{"id":"dQw4w9WgXcQ","likes":4200,"dislikes":120,"rating":4.8,"viewCount":90000,"deleted":false}"""
    val data = ReturnYouTubeDislikeServiceImpl.parseVotes(json)
    assertEquals(4200L, data.likes)
    assertEquals(120L, data.dislikes)
    assertFalse(data.isDeleted)
  }

  @Test
  fun signIn_parsesDeviceCodeResponse() {
    val json = """{"device_code":"dev","user_code":"ABCD-EFGH","verification_url":"https://www.google.com/device","expires_in":1800,"interval":5}"""
    val response = YouTubeSignInService.parseDeviceCode(json)
    assertEquals("ABCD-EFGH", response.userCode)
    assertEquals(5, response.intervalSeconds)
  }

  @Test
  fun contentService_parsesFeedAndFiltersShorts() {
    val json = """
      {
        "contents": [
          {
            "videoRenderer": {
              "videoId": "abc123def45",
              "title": { "simpleText": "Full Video Review" },
              "ownerText": { "runs": [{ "text": "Tech Channel" }] },
              "lengthText": { "simpleText": "12:34" },
              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/abc/hq.jpg" }] }
            }
          },
          {
            "videoRenderer": {
              "videoId": "xyz987uvw65",
              "title": { "simpleText": "Quick Tip #shorts" },
              "ownerText": { "runs": [{ "text": "Tech Channel" }] },
              "lengthText": { "simpleText": "0:45" },
              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/xyz/hq.jpg" }] }
            }
          }
        ]
      }
    """.trimIndent()
    val group = YouTubeContentService.parseMediaGroup("Home", json, true)
    assertEquals(1, group.items.size)
    assertEquals("abc123def45", group.items[0].videoId)
    assertEquals(754_000L, group.items[0].durationMs)

    val allItems = YouTubeContentService.parseMediaGroup("Home", json, false).items
    assertEquals(2, allItems.size)
    assertEquals(1, YouTubeContentService.filterShorts(allItems, true).size)
  }

  @Test
  fun mediaItemService_parsesPlayerMetadata() {
    val json = """
      {
        "videoDetails": {
          "title": "Sample Stream",
          "author": "Creator",
          "shortDescription": "Demo",
          "lengthSeconds": "300",
          "isLiveContent": false
        },
        "streamingData": {
          "hlsManifestUrl": "https://example.invalid/master.m3u8",
          "adaptiveFormats": [{ "url": "https://example.invalid/video.mp4" }]
        }
      }
    """.trimIndent()
    val info = YouTubeMediaItemService.parseFormatInfo("dQw4w9WgXcQ", json)
    assertEquals("Sample Stream", info.title)
    assertEquals(300_000L, info.durationMs)
    assertEquals(1, info.adaptiveUrls.size)
  }

  @Test
  fun lruCache_evictsExpiredAndOldestEntries() {
    val cache = SimpleLruCache<String, String>(2, 10_000L)
    cache.put("a", "1", 0L)
    cache.put("b", "2", 0L)
    cache.get("a", 1_000L)
    cache.put("c", "3", 1_000L)
    assertNull(cache.get("b", 1_000L))
    assertEquals("1", cache.get("a", 1_000L))
    assertNull(cache.get("a", 15_000L))
  }

  @Test
  fun mediaServiceSingleton_wiresAllServices() {
    val service = YouTubeMediaService.instance()
    assertNotNull(service.contentService)
    assertNotNull(service.mediaItemService)
    assertNotNull(service.signInService)
    assertNotNull(service.sponsorBlockService)
    assertNotNull(service.deArrowService)
    assertNotNull(service.dislikeService)
    assertNotNull(service.commentsService)
    assertEquals(InnerTubeConfig.BROWSE_ID_HOME, "FEwhat_to_watch")
    assertEquals(MediaItem.TYPE_VIDEO, 0)
  }
}
