package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.state.StreamResolutionState
import com.github.vkay94.dtpv.DoubleTapConfig
import com.github.vkay94.dtpv.DoubleTapGestureState
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData
import com.liskovsoft.mediaserviceinterfaces.data.PlayabilityStatus
import com.liskovsoft.sharedutils.helpers.Helpers
import com.r0adkll.slidr.SlidrDismissCalculator
import com.r0adkll.slidr.model.SlidrConfig
import io.github.aleixrodriala.newtube.services.playback.PlaybackUiState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val QUALITY_OPTIONS = listOf(360, 720, 1080)

@Composable
fun MiniPlayerBar(
  playback: PlaybackUiState,
  onExpand: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val item = playback.currentItem ?: return
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onExpand)
      .testTag("mini_player_bar"),
  ) {
    Column {
      LinearProgressIndicator(
        progress = { playback.progressFraction },
        modifier = Modifier
          .fillMaxWidth()
          .height(2.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AsyncImage(
          model = item.thumbnailUrl,
          contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .width(68.dp)
            .aspectRatio(16f / 9f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = playback.displayTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = item.author,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("mini_play_pause_button")) {
          Icon(
            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play),
          )
        }
        IconButton(onClick = onClose, modifier = Modifier.testTag("mini_close_button")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_player),
          )
        }
      }
    }
  }
}

@Composable
fun WatchPlayerOverlay(
  playback: PlaybackUiState,
  streamState: StreamResolutionState,
  maxQualityHeight: Int,
  isAudioOnlyMode: Boolean,
  dislikeData: DislikeData?,
  player: Player?,
  onMinimize: () -> Unit,
  onClose: () -> Unit,
  onRetry: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekBy: (Long) -> Unit,
  onSelectSpeed: (Float) -> Unit,
  onSelectQuality: (Int) -> Unit,
  onToggleAudioOnly: (Boolean) -> Unit,
  onToggleRepeat: (Boolean) -> Unit,
  onEnterPip: () -> Unit,
  onSaveVideo: () -> Unit,
  onSaveAudio: () -> Unit,
) {
  val item = playback.currentItem ?: return
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val slidrConfig = remember { SlidrConfig() }
  val doubleTapState = remember { DoubleTapGestureState(DoubleTapConfig()) }
  var doubleTapFeedbackMs by remember { mutableIntStateOf(0) }

  LaunchedEffect(doubleTapFeedbackMs) {
    if (doubleTapFeedbackMs != 0) {
      delay(800L)
      doubleTapFeedbackMs = 0
      doubleTapState.reset()
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier
      .fillMaxSize()
      .offset { IntOffset(0, dragOffsetY.roundToInt()) }
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .pointerInput(Unit) {
        detectVerticalDragGestures(
          onDragEnd = {
            if (SlidrDismissCalculator.shouldDismiss(dragOffsetY, 900f, 0f, slidrConfig)) {
              onMinimize()
            }
            dragOffsetY = 0f
          },
          onDragCancel = { dragOffsetY = 0f },
          onVerticalDrag = { _, dragAmount ->
            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
          },
        )
      }
      .testTag("watch_player_overlay"),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(onClick = onMinimize, modifier = Modifier.testTag("player_minimize_button")) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_minimize_player))
        }
        Row {
          IconButton(onClick = onEnterPip, modifier = Modifier.testTag("player_pip_button")) {
            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = stringResource(R.string.cd_enter_pip))
          }
          IconButton(onClick = onClose, modifier = Modifier.testTag("player_close_button")) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_player))
          }
        }
      }

      // Video surface with Double-Tap seek zone
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .pointerInput(item.videoId) {
            detectTapGestures(
              onDoubleTap = { offset ->
                val normX = if (size.width > 0) offset.x / size.width else 0.5f
                val delta = doubleTapState.onTap(normX, System.currentTimeMillis())
                if (delta != 0) {
                  doubleTapFeedbackMs = delta
                  onSeekBy(if (delta > 0) 10_000L else -10_000L)
                }
              },
            )
          },
      ) {
        when (streamState) {
          is StreamResolutionState.Ready -> {
            if (player != null) {
              AndroidView(
                factory = { ctx ->
                  PlayerView(ctx).apply {
                    useController = true
                    this.player = player
                  }
                },
                update = { view ->
                  if (view.player !== player) {
                    view.player = player
                  }
                },
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
            if (streamState.isAudioOnly) {
              Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(16.dp)
                  .testTag("stream_audio_only_badge"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = stringResource(R.string.label_audio_only_active),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                }
              }
            }
            if (streamState.clientUsed.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(8.dp)
                  .testTag("stream_client_badge"),
              ) {
                Text(
                  text = stringResource(R.string.label_stream_badge, streamState.clientUsed, streamState.qualityLabel),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }

          StreamResolutionState.Idle,
          StreamResolutionState.Resolving -> {
            AsyncImage(
              model = item.thumbnailUrl,
              contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Surface(
              color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
                .testTag("stream_resolving_indicator"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.label_stream_resolving),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }
          }

          is StreamResolutionState.Unavailable -> {
            AsyncImage(
              model = item.thumbnailUrl,
              contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            val titleRes = when (streamState.kind) {
              PlayabilityStatus.Kind.AGE_RESTRICTED -> R.string.label_stream_age_restricted_title
              PlayabilityStatus.Kind.REGION_RESTRICTED -> R.string.label_stream_region_restricted_title
              PlayabilityStatus.Kind.LOGIN_REQUIRED -> R.string.label_stream_login_required_title
              PlayabilityStatus.Kind.TEMPORARILY_BLOCKED -> R.string.label_stream_blocked_title
              PlayabilityStatus.Kind.LIVE_STREAM_OFFLINE -> R.string.label_stream_live_offline_title
              else -> R.string.label_stream_unavailable_title
            }
            StreamStatusOverlay(
              title = stringResource(titleRes),
              detail = streamState.reason,
              tag = "stream_unavailable_overlay",
              onRetry = onRetry,
              modifier = Modifier.align(Alignment.Center),
            )
          }

          is StreamResolutionState.CipherRequired -> {
            AsyncImage(
              model = item.thumbnailUrl,
              contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            val clientName = streamState.clientUsed.ifBlank { "InnerTube" }
            val desc = stringResource(
              if (streamState.hasNParam) R.string.label_stream_cipher_desc_n else R.string.label_stream_cipher_desc,
              streamState.cipherCount,
              clientName,
            )
            StreamStatusOverlay(
              title = stringResource(R.string.label_stream_cipher_title),
              detail = desc,
              tag = "stream_cipher_overlay",
              onRetry = onRetry,
              modifier = Modifier.align(Alignment.Center),
            )
          }

          is StreamResolutionState.Error -> {
            AsyncImage(
              model = item.thumbnailUrl,
              contentDescription = stringResource(R.string.cd_video_thumbnail, playback.displayTitle),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            StreamStatusOverlay(
              title = stringResource(R.string.label_stream_error_title),
              detail = streamState.message,
              tag = "stream_error_overlay",
              onRetry = onRetry,
              modifier = Modifier.align(Alignment.Center),
            )
          }
        }

        if (doubleTapFeedbackMs != 0) {
          Surface(
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.align(Alignment.Center),
          ) {
            Text(
              text = "${if (doubleTapFeedbackMs > 0) "+" else ""}${doubleTapFeedbackMs / 1000}s",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!playback.deArrowTitleOverride.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = stringResource(R.string.label_dearrow_applied),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        playback.activeSponsorCategory?.let { category ->
          Surface(
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = stringResource(R.string.label_sponsor_skipped, category),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Text(
          text = playback.displayTitle,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = item.author,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Return YouTube Dislike stats
        dislikeData?.let { ryd ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Outlined.ThumbUp, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
              Text(Helpers.formatCompactCount(ryd.likes), style = MaterialTheme.typography.labelMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Outlined.ThumbDown, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(Helpers.formatCompactCount(ryd.dislikes), style = MaterialTheme.typography.labelMedium)
            }
          }
        }

        // Transport controls
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.testTag("player_rewind_button")) {
            Icon(Icons.Rounded.FastRewind, contentDescription = stringResource(R.string.cd_rewind_10))
          }
          Button(onClick = onTogglePlayPause, modifier = Modifier.testTag("player_play_pause_button")) {
            Icon(
              imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play))
          }
          IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.testTag("player_forward_button")) {
            Icon(Icons.Rounded.FastForward, contentDescription = stringResource(R.string.cd_forward_10))
          }
          IconButton(onClick = { onToggleRepeat(!playback.repeatEnabled) }, modifier = Modifier.testTag("player_repeat_button")) {
            Icon(
              imageVector = if (playback.repeatEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
              contentDescription = stringResource(R.string.label_repeat),
              tint = if (playback.repeatEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Speed chips
        Text(stringResource(R.string.label_speed), style = MaterialTheme.typography.titleSmall)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SPEED_OPTIONS.forEach { spd ->
            FilterChip(
              selected = playback.playbackSpeed == spd,
              onClick = { onSelectSpeed(spd) },
              label = { Text("${spd}x") },
              modifier = Modifier.testTag("speed_chip_${spd.toString().replace('.', '_')}"),
            )
          }
        }

        // Quality & Audio-Only chips
        Text(stringResource(R.string.label_stream_mode), style = MaterialTheme.typography.titleSmall)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          QUALITY_OPTIONS.forEach { height ->
            val labelRes = when (height) {
              360 -> R.string.label_quality_360p
              720 -> R.string.label_quality_720p
              else -> R.string.label_quality_1080p
            }
            FilterChip(
              selected = !isAudioOnlyMode && maxQualityHeight == height,
              onClick = {
                if (isAudioOnlyMode) onToggleAudioOnly(false)
                onSelectQuality(height)
              },
              label = { Text(stringResource(labelRes)) },
              modifier = Modifier.testTag("quality_chip_${height}p"),
            )
          }
          FilterChip(
            selected = isAudioOnlyMode,
            onClick = { onToggleAudioOnly(!isAudioOnlyMode) },
            label = { Text(stringResource(R.string.label_stream_audio_only)) },
            modifier = Modifier.testTag("audio_only_toggle_chip"),
          )
        }

        // Offline actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onSaveVideo,
            modifier = Modifier
              .weight(1f)
              .testTag("player_save_video_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_save_video))
          }
          OutlinedButton(
            onClick = onSaveAudio,
            modifier = Modifier
              .weight(1f)
              .testTag("player_save_audio_button"),
          ) {
            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_save_audio))
          }
        }
      }
    }
  }
}

@Composable
private fun StreamStatusOverlay(
  title: String,
  detail: String,
  tag: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = modifier
      .padding(horizontal = 20.dp, vertical = 12.dp)
      .testTag(tag),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      if (detail.isNotBlank()) {
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
      OutlinedButton(
        onClick = onRetry,
        modifier = Modifier.testTag("stream_retry_button"),
      ) {
        Text(stringResource(R.string.action_retry))
      }
    }
  }
}
