package io.github.aleixrodriala.newtube.services.downloads

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

/**
 * Immutable metadata describing an offline video or audio download item.
 */
data class DownloadEntry(
    val videoId: String,
    val title: String,
    val author: String,
    val qualityLabel: String,
    val isAudioOnly: Boolean,
    val localPath: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val createdAtMs: Long = System.currentTimeMillis(),
    val errorMessage: String? = null,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}
