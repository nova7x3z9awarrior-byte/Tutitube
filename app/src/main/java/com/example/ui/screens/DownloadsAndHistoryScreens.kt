package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.aleixrodriala.newtube.services.downloads.DownloadEntry
import io.github.aleixrodriala.newtube.services.downloads.DownloadStatus

@Composable
fun HistoryScreen(
  historyItems: List<MediaItem>,
  onVideoClick: (MediaItem, List<MediaItem>) -> Unit,
  onClearHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (historyItems.isEmpty()) {
    EmptyStateView(
      icon = Icons.Outlined.History,
      title = stringResource(R.string.history_empty_title),
      description = stringResource(R.string.history_empty_desc),
      modifier = modifier,
    )
    return
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("history_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "history_header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.nav_history),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(
          onClick = onClearHistory,
          modifier = Modifier.testTag("clear_history_button"),
        ) {
          Text(stringResource(R.string.action_clear))
        }
      }
    }

    items(
      items = historyItems,
      key = { it.videoId },
      contentType = { "history_video" },
    ) { item ->
      VideoCard(
        item = item,
        onClick = { onVideoClick(item, historyItems) },
      )
    }
  }
}

@Composable
fun DownloadsScreen(
  downloads: List<DownloadEntry>,
  downloadsPath: String,
  onCancelDownload: (String) -> Unit,
  onDeleteDownload: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (downloads.isEmpty()) {
    Column(modifier = modifier.fillMaxSize()) {
      EmptyStateView(
        icon = Icons.Outlined.DownloadForOffline,
        title = stringResource(R.string.downloads_empty_title),
        description = stringResource(R.string.downloads_empty_desc),
        modifier = Modifier.weight(1f),
      )
      if (downloadsPath.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          Text(
            text = "${stringResource(R.string.label_downloads_path)}: $downloadsPath",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }
    return
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("downloads_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    items(
      items = downloads,
      key = { it.videoId },
      contentType = { "download_entry" },
    ) { entry ->
      DownloadItemCard(
        entry = entry,
        onCancel = { onCancelDownload(entry.videoId) },
        onDelete = { onDeleteDownload(entry.videoId) },
      )
    }
  }
}

@Composable
private fun DownloadItemCard(
  entry: DownloadEntry,
  onCancel: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = if (entry.isAudioOnly) Icons.Rounded.AudioFile else Icons.Rounded.Movie,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${entry.author} • ${entry.qualityLabel} • ${entry.status.name}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (entry.status == DownloadStatus.DOWNLOADING || entry.status == DownloadStatus.QUEUED) {
          IconButton(onClick = onCancel) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_cancel_download),
            )
          }
        } else {
          IconButton(onClick = onDelete) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.cd_delete_item),
            )
          }
        }
      }

      if (entry.status == DownloadStatus.DOWNLOADING) {
        LinearProgressIndicator(
          progress = { entry.progressFraction },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      val sizeLabel = if (entry.totalBytes > 0L) {
        "${StoragePathHelper.formatBytes(entry.downloadedBytes)} / ${StoragePathHelper.formatBytes(entry.totalBytes)}"
      } else {
        StoragePathHelper.formatBytes(entry.downloadedBytes)
      }
      Text(
        text = entry.errorMessage ?: sizeLabel,
        style = MaterialTheme.typography.bodySmall,
        color = if (entry.status == DownloadStatus.FAILED) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      )
    }
  }
}
