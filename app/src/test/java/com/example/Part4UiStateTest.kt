package com.example

import com.example.ui.state.LocalMediaItem
import com.example.ui.state.WatchHistoryCodec
import com.example.ui.state.displayThumbnailUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part4UiStateTest {

  @Test
  fun watchHistoryCodec_roundTripsAndDeduplicates() {
    val first = LocalMediaItem("abc123def45", "Video One", "Creator A", "ch1", "https://i.ytimg.com/1.jpg", 120_000L, "1d ago")
    val second = LocalMediaItem("xyz987uvw65", "Video Two", "Creator B", "ch2", "https://i.ytimg.com/2.jpg", 240_000L, "2d ago")

    var history = WatchHistoryCodec.record(emptyList(), first)
    history = WatchHistoryCodec.record(history, second)
    // Re-opening first moves it to the top without duplicating.
    history = WatchHistoryCodec.record(history, first)

    assertEquals(2, history.size)
    assertEquals("abc123def45", history[0].videoId)

    val encoded = WatchHistoryCodec.encode(history)
    val decoded = WatchHistoryCodec.decode(encoded)
    assertEquals(2, decoded.size)
    assertEquals("Video One", decoded[0].title)
    assertEquals("Creator B", decoded[1].author)
    assertTrue(decoded[0].displayThumbnailUrl.contains("1.jpg"))
  }

  @Test
  fun watchHistoryCodec_handlesBlankOrInvalidJson() {
    assertTrue(WatchHistoryCodec.decode("").isEmpty())
    assertTrue(WatchHistoryCodec.decode("not-json").isEmpty())
  }
}
