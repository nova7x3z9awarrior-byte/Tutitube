package com.example.ui.state

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight JSON serializer/store for local watch history stored in GlobalPreferences.
 */
object WatchHistoryCodec {
  private const val MAX_HISTORY_ITEMS = 100

  fun encode(items: List<MediaItem>): String {
    val array = JSONArray()
    items.take(MAX_HISTORY_ITEMS).forEach { item ->
      val videoId = item.videoId ?: return@forEach
      val obj = JSONObject().apply {
        put("videoId", videoId)
        put("title", item.title.orEmpty())
        put("author", item.author.orEmpty())
        put("channelId", item.channelId.orEmpty())
        put("thumbnailUrl", item.displayThumbnailUrl)
        put("durationMs", item.durationMs)
        put("publishedText", item.displayPublishedText)
        put("type", item.type)
        put("isLive", item.isLive)
      }
      array.put(obj)
    }
    return array.toString()
  }

  fun decode(rawJson: String?): List<MediaItem> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(rawJson)
      val out = ArrayList<MediaItem>(array.length())
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val videoId = obj.optString("videoId", "")
        if (videoId.isEmpty()) continue
        out.add(
          LocalMediaItem(
            mVideoId = videoId,
            mTitle = obj.optString("title", ""),
            mAuthor = obj.optString("author", ""),
            mChannelId = obj.optString("channelId", ""),
            mThumbnailUrl = obj.optString("thumbnailUrl", ""),
            mDurationMs = obj.optLong("durationMs", 0L),
            mPublishedText = obj.optString("publishedText", ""),
            mType = obj.optInt("type", MediaItem.TYPE_VIDEO),
            mIsLive = obj.optBoolean("isLive", false),
          ),
        )
      }
      out
    }.getOrDefault(emptyList())
  }

  fun record(existing: List<MediaItem>, item: MediaItem): List<MediaItem> {
    val vid = item.videoId ?: return existing
    if (vid.isBlank()) return existing
    return (listOf(item) + existing.filterNot { it.videoId == vid })
      .take(MAX_HISTORY_ITEMS)
  }
}
