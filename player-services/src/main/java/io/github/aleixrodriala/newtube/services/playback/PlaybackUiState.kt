package io.github.aleixrodriala.newtube.services.playback

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem

/**
 * Immutable snapshot of playback state shared across the full player, mini-player, and PiP UI.
 */
data class PlaybackUiState(
    val currentItem: MediaItem? = null,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val selectedQualityHeight: Int = 1080,
    val isAudioOnly: Boolean = false,
    val isPipActive: Boolean = false,
    val repeatEnabled: Boolean = false,
    val activeSponsorCategory: String? = null,
    val deArrowTitleOverride: String? = null,
    val errorMessage: String? = null,
) {
    val displayTitle: String
        get() = deArrowTitleOverride?.takeIf { it.isNotBlank() } ?: currentItem?.title.orEmpty()

    val hasNext: Boolean
        get() = currentIndex in 0 until (queue.size - 1)

    val hasPrevious: Boolean
        get() = currentIndex > 0

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}
