package io.github.aleixrodriala.newtube.services.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.liskovsoft.mediaserviceinterfaces.ServiceManager
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.aleixrodriala.sabr.SabrProtocolConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware controller connecting UI layers to [MediaPlaybackService] while coordinating
 * SponsorBlock skipping, DeArrow title overrides, speed, repeat, and queue state.
 */
class PlaybackManager(
    context: Context,
    private val service: ServiceManager = YouTubeServiceManager.instance(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sponsorSkipController = SponsorBlockSkipController()

    private val _uiState = MutableStateFlow(
        PlaybackUiState(selectedQualityHeight = SabrProtocolConfig.DEFAULT_MAX_OFFLINE_HEIGHT),
    )
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sponsorBlockEnabled: Boolean = true
    private var deArrowEnabled: Boolean = true

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else stopProgressPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = controller?.duration?.coerceAtLeast(0L) ?: it.durationMs,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer error", error)
            _uiState.update { it.copy(errorMessage = error.localizedMessage ?: "Playback failed") }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, MediaPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { mc ->
                        controller = mc
                        mc.addListener(playerListener)
                        _uiState.update {
                            it.copy(
                                isPlaying = mc.isPlaying,
                                durationMs = mc.duration.coerceAtLeast(0L),
                                positionMs = mc.currentPosition.coerceAtLeast(0L),
                            )
                        }
                    }
                    .onFailure { Log.e(TAG, "Failed to bind MediaController", it) }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun playItem(
        item: MediaItem,
        streamUrl: String?,
        queue: List<MediaItem> = listOf(item),
        startPositionMs: Long = 0L,
        refreshEnhancements: Boolean = true,
    ) {
        val index = queue.indexOfFirst { it.videoId == item.videoId }.takeIf { it >= 0 } ?: 0
        val sameVideo = _uiState.value.currentItem?.videoId == item.videoId
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        if (!sameVideo || refreshEnhancements) {
            sponsorSkipController.clear()
        }
        _uiState.update {
            it.copy(
                currentItem = item,
                queue = queue,
                currentIndex = index,
                positionMs = safeStartMs,
                durationMs = item.durationMs.takeIf { d -> d > 0L } ?: if (sameVideo) it.durationMs else 0L,
                activeSponsorCategory = if (sameVideo && !refreshEnhancements) it.activeSponsorCategory else null,
                deArrowTitleOverride = if (sameVideo && !refreshEnhancements) it.deArrowTitleOverride else null,
                errorMessage = null,
            )
        }

        if (!streamUrl.isNullOrBlank() && streamUrl.startsWith("https://")) {
            val metadata = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.author)
                .build()
            val media3Item = Media3Item.Builder()
                .setMediaId(item.videoId)
                .setUri(streamUrl)
                .setMediaMetadata(metadata)
                .build()
            controller?.apply {
                setMediaItem(media3Item, safeStartMs)
                prepare()
                play()
            }
        } else if (!sameVideo) {
            controller?.apply {
                stop()
                clearMediaItems()
            }
        }

        if (refreshEnhancements) {
            fetchEnhancements(item.videoId)
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        controller?.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val base = controller?.currentPosition ?: _uiState.value.positionMs
        seekTo(base + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.25f, 2.5f)
        controller?.setPlaybackSpeed(safeSpeed)
        _uiState.update { it.copy(playbackSpeed = safeSpeed) }
    }

    fun setRepeatEnabled(enabled: Boolean) {
        controller?.repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _uiState.update { it.copy(repeatEnabled = enabled) }
    }

    fun setQualityHeight(height: Int) {
        _uiState.update { it.copy(selectedQualityHeight = height) }
    }

    fun setPipActive(active: Boolean) {
        _uiState.update { it.copy(isPipActive = active) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        sponsorBlockEnabled = enabled
    }

    fun setDeArrowEnabled(enabled: Boolean) {
        deArrowEnabled = enabled
    }

    fun getPlayer(): Player? = controller

    fun release() {
        stopProgressPolling()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        scope.cancel()
    }

    private fun fetchEnhancements(videoId: String?) {
        if (videoId.isNullOrBlank()) return
        scope.launch(Dispatchers.IO) {
            if (sponsorBlockEnabled) {
                runCatching { service.mediaItemService.getSponsorSegments(videoId).orEmpty() }
                    .onSuccess { segments -> sponsorSkipController.loadSegments(videoId, segments) }
                    .onFailure { Log.d(TAG, "SponsorBlock unavailable for $videoId") }
            }
            if (deArrowEnabled) {
                runCatching { service.mediaItemService.getDeArrowDataObserve(videoId).blockingFirst() }
                    .onSuccess { branding ->
                        val title = branding?.title
                        if (!title.isNullOrBlank()) {
                            _uiState.update { current ->
                                if (current.currentItem?.videoId == videoId) {
                                    current.copy(deArrowTitleOverride = title)
                                } else {
                                    current
                                }
                            }
                        }
                    }
                    .onFailure { Log.d(TAG, "DeArrow unavailable for $videoId") }
            }
        }
    }

    private fun startProgressPolling() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.coerceAtLeast(_uiState.value.durationMs)
                    val skipSegment = sponsorSkipController.checkPositionForSkip(pos, sponsorBlockEnabled)
                    if (skipSegment != null) {
                        mc.seekTo(skipSegment.endMs)
                        _uiState.update {
                            it.copy(
                                positionMs = skipSegment.endMs,
                                durationMs = dur,
                                activeSponsorCategory = skipSegment.category,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    companion object {
        private const val TAG = "PlaybackManager"
        private const val PROGRESS_POLL_INTERVAL_MS = 500L
    }
}
