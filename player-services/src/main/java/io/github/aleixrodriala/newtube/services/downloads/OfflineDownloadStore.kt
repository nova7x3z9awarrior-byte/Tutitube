package io.github.aleixrodriala.newtube.services.downloads

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic JSON manifest store for offline downloads stored inside app-scoped storage.
 */
class OfflineDownloadStore(private val manifestFile: File) {

    @Synchronized
    fun loadAll(): List<DownloadEntry> {
        if (!manifestFile.exists()) return emptyList()
        return runCatching {
            val content = manifestFile.readText(Charsets.UTF_8)
            if (content.isBlank()) return emptyList()
            val array = JSONArray(content)
            val entries = ArrayList<DownloadEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val statusName = obj.optString("status", DownloadStatus.QUEUED.name)
                val status = runCatching { DownloadStatus.valueOf(statusName) }
                    .getOrDefault(DownloadStatus.FAILED)
                entries.add(
                    DownloadEntry(
                        videoId = obj.optString("videoId", ""),
                        title = obj.optString("title", ""),
                        author = obj.optString("author", ""),
                        qualityLabel = obj.optString("qualityLabel", ""),
                        isAudioOnly = obj.optBoolean("isAudioOnly", false),
                        localPath = obj.optString("localPath", ""),
                        downloadedBytes = obj.optLong("downloadedBytes", 0L),
                        totalBytes = obj.optLong("totalBytes", 0L),
                        status = status,
                        createdAtMs = obj.optLong("createdAtMs", 0L),
                        errorMessage = obj.optString("errorMessage").takeIf { it.isNotEmpty() },
                    ),
                )
            }
            entries
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveAll(entries: List<DownloadEntry>) {
        manifestFile.parentFile?.mkdirs()
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("videoId", entry.videoId)
                put("title", entry.title)
                put("author", entry.author)
                put("qualityLabel", entry.qualityLabel)
                put("isAudioOnly", entry.isAudioOnly)
                put("localPath", entry.localPath)
                put("downloadedBytes", entry.downloadedBytes)
                put("totalBytes", entry.totalBytes)
                put("status", entry.status.name)
                put("createdAtMs", entry.createdAtMs)
                if (!entry.errorMessage.isNullOrEmpty()) {
                    put("errorMessage", entry.errorMessage)
                }
            }
            array.put(obj)
        }
        val tmp = File(manifestFile.parentFile, "${manifestFile.name}.tmp")
        tmp.writeText(array.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(manifestFile)) {
            manifestFile.writeText(array.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }
}
