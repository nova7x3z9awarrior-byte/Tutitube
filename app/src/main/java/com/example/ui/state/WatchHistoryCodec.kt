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
      val obj = JSONObject().apply {
        put("videoId", item.videoId)
        put("title", item.title)
        put("author", item.author)
        put("channelId", item.channelId)
        put("thumbnailUrl", item.thumbnailUrl)
        put("durationMs", item.durationMs)
        put("viewCount", item.viewCount)
        put("publishedText", item.publishedText)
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
          MediaItem(
            videoId,
            obj.optString("title", ""),
            obj.optString("author", ""),
            obj.optString("channelId", ""),
            obj.optString("thumbnailUrl", ""),
            obj.optLong("durationMs", 0L),
            obj.optLong("viewCount", 0L),
            obj.optString("publishedText", ""),
            obj.optInt("type", MediaItem.TYPE_VIDEO),
            obj.optBoolean("isLive", false),
          ),
        )
      }
      out
    }.getOrDefault(emptyList())
  }

  fun record(existing: List<MediaItem>, item: MediaItem): List<MediaItem> {
    if (item.videoId.isBlank()) return existing
    return (listOf(item) + existing.filterNot { it.videoId == item.videoId })
      .take(MAX_HISTORY_ITEMS)
  }
}
