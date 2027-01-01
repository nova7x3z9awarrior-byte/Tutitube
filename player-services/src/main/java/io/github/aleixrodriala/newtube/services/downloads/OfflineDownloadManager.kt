package io.github.aleixrodriala.newtube.services.downloads

import android.content.Context
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.liskovsoft.sharedutils.mylogger.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Streaming offline downloader with bounded concurrency (max 2 parallel jobs),
 * throttled progress emission, and app-scoped storage (no broad storage permissions).
 */
class OfflineDownloadManager(context: Context) {
    private val appContext = context.applicationContext
    private val downloadsDir: File = StoragePathHelper.getDownloadsDirectory(appContext)
        ?: File(appContext.filesDir, "NewTubeDownloads").also { it.mkdirs() }
    private val store = OfflineDownloadStore(File(downloadsDir, MANIFEST_FILE_NAME))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencyGate = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow(store.loadAll())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    fun enqueue(
        videoId: String,
        title: String,
        author: String,
        streamUrl: String,
        qualityLabel: String,
        isAudioOnly: Boolean,
    ) {
        if (videoId.isBlank() || streamUrl.isBlank()) return
        val extension = if (isAudioOnly) "m4a" else "mp4"
        val safeName = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val targetFile = File(downloadsDir, "${safeName}_${if (isAudioOnly) "audio" else qualityLabel}.$extension")

        val entry = DownloadEntry(
            videoId = videoId,
            title = title,
            author = author,
            qualityLabel = qualityLabel,
            isAudioOnly = isAudioOnly,
            localPath = targetFile.absolutePath,
            status = DownloadStatus.QUEUED,
        )
        upsert(entry, persist = true)

        activeJobs.remove(videoId)?.cancel()
        val job = scope.launch {
            concurrencyGate.withPermit {
                performDownload(entry, streamUrl, targetFile)
            }
        }
        activeJobs[videoId] = job
    }

    fun cancel(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        val existing = _downloads.value.firstOrNull { it.videoId == videoId } ?: return
        upsert(existing.copy(status = DownloadStatus.CANCELLED), persist = true)
    }

    fun delete(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        val existing = _downloads.value.firstOrNull { it.videoId == videoId }
        if (existing != null) {
            runCatching { File(existing.localPath).delete() }
        }
        _downloads.update { list ->
            val updated = list.filterNot { it.videoId == videoId }
            store.saveAll(updated)
            updated
        }
    }

    fun release() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.cancel()
    }

    private fun performDownload(entry: DownloadEntry, streamUrl: String, targetFile: File) {
        val url = URL(streamUrl)
        if (!"https".equals(url.protocol, ignoreCase = true)) {
            upsert(entry.copy(status = DownloadStatus.FAILED, errorMessage = "Only HTTPS URLs are allowed"), persist = true)
            return
        }
        var conn: HttpURLConnection? = null
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                upsert(entry.copy(status = DownloadStatus.FAILED, errorMessage = "HTTP $code"), persist = true)
                return
            }
            val total = conn.contentLengthLong.coerceAtLeast(0L)
            upsert(entry.copy(status = DownloadStatus.DOWNLOADING, totalBytes = total), persist = true)

            var downloaded = 0L
            var lastEmitMs = 0L
            BufferedInputStream(conn.inputStream, BUFFER_SIZE).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= PROGRESS_THROTTLE_MS) {
                            lastEmitMs = now
                            upsert(
                                entry.copy(
                                    status = DownloadStatus.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                ),
                                persist = false,
                            )
                        }
                    }
                    output.flush()
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            upsert(
                entry.copy(
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = downloaded,
                    totalBytes = if (total > 0L) total else downloaded,
                ),
                persist = true,
            )
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (ex: Exception) {
            tempFile.delete()
            Log.e(TAG, "Download failed for ${entry.videoId}", ex)
            upsert(
                entry.copy(
                    status = DownloadStatus.FAILED,
                    errorMessage = ex.localizedMessage ?: "Download failed",
                ),
                persist = true,
            )
        } finally {
            conn?.disconnect()
            activeJobs.remove(entry.videoId)
        }
    }

    private fun upsert(entry: DownloadEntry, persist: Boolean) {
        _downloads.update { current ->
            val idx = current.indexOfFirst { it.videoId == entry.videoId }
            val updated = if (idx >= 0) {
                current.toMutableList().apply { set(idx, entry) }
            } else {
                listOf(entry) + current
            }
            if (persist) store.saveAll(updated)
            updated
        }
    }

    companion object {
        private const val TAG = "OfflineDownloadManager"
        private const val MANIFEST_FILE_NAME = "downloads_manifest.json"
        private const val BUFFER_SIZE = 16 * 1024
        private const val MAX_CONCURRENT_DOWNLOADS = 2
        private const val PROGRESS_THROTTLE_MS = 250L
    }
}
