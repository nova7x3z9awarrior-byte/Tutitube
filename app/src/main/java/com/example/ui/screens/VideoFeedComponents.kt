package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.state.FeedState
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.helpers.Helpers

@Composable
fun VideoFeedList(
  feedState: FeedState,
  emptyIcon: ImageVector,
  emptyTitle: String,
  emptyDesc: String,
  onRetry: () -> Unit,
  onVideoClick: (MediaItem, List<MediaItem>) -> Unit,
  modifier: Modifier = Modifier,
  onLoadMore: (() -> Unit)? = null,
  onReauthorize: (() -> Unit)? = null,
  onBrowseAnonymous: (() -> Unit)? = null,
  reauthBannerMessage: String? = null,
  contentPadding: PaddingValues = PaddingValues(16.dp),
) {
  when (feedState) {
    is FeedState.Idle -> EmptyStateView(
      icon = emptyIcon,
      title = emptyTitle,
      description = emptyDesc,
      actionLabel = stringResource(R.string.action_retry),
      onAction = onRetry,
      modifier = modifier.testTag("feed_idle_state"),
    )

    is FeedState.Loading -> Box(
      modifier = modifier
        .fillMaxSize()
        .testTag("feed_loading_state"),
      contentAlignment = Alignment.Center,
    ) {
      CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }

    is FeedState.Error -> {
      val (errorIcon, errorTitle) = when (feedState.kind) {
        FeedErrorKind.NETWORK -> Icons.Outlined.CloudOff to stringResource(R.string.error_title_network)
        FeedErrorKind.HTTP -> Icons.Outlined.ErrorOutline to if (feedState.httpStatusCode > 0) {
          "${stringResource(R.string.error_title_http)} (HTTP ${feedState.httpStatusCode})"
        } else {
          stringResource(R.string.error_title_http)
        }
        FeedErrorKind.PARSE -> Icons.Outlined.BrokenImage to stringResource(R.string.error_title_parse)
        FeedErrorKind.AUTH -> Icons.Outlined.Lock to if (feedState.requiresReauth) {
          stringResource(R.string.label_auth_reauth_title)
        } else {
          stringResource(R.string.error_title_auth)
        }
        FeedErrorKind.CONFIG -> Icons.Outlined.Settings to stringResource(R.string.error_title_config)
        FeedErrorKind.UNKNOWN -> Icons.Outlined.ErrorOutline to stringResource(R.string.error_title_unknown)
      }
      val primaryLabel = if (feedState.requiresReauth && onReauthorize != null) {
        stringResource(R.string.action_reauthorize_google)
      } else {
        stringResource(R.string.action_retry)
      }
      val primaryAction = if (feedState.requiresReauth && onReauthorize != null) {
        onReauthorize
      } else {
        onRetry
      }
      EmptyStateView(
        icon = errorIcon,
        title = errorTitle,
        description = feedState.message,
        actionLabel = primaryLabel,
        onAction = primaryAction,
        secondaryActionLabel = if (feedState.requiresReauth && onBrowseAnonymous != null) {
          stringResource(R.string.action_browse_without_signin)
        } else {
          null
        },
        onSecondaryAction = if (feedState.requiresReauth) onBrowseAnonymous else null,
        isAuthAction = feedState.requiresReauth && onReauthorize != null,
        modifier = modifier.testTag("feed_error_state"),
      )
    }

    is FeedState.Success -> {
      if (feedState.items.isEmpty()) {
        EmptyStateView(
          icon = Icons.Outlined.VideoLibrary,
          title = emptyTitle,
          description = emptyDesc,
          actionLabel = stringResource(R.string.action_retry),
          onAction = onRetry,
          modifier = modifier.testTag("feed_empty_state"),
        )
      } else {
        val listState = rememberLazyListState()
        val shouldLoadMore by remember(feedState.items.size, feedState.hasNextPage, feedState.isLoadingMore) {
          derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            feedState.hasNextPage && !feedState.isLoadingMore && lastVisible >= feedState.items.size - 3
          }
        }
        LaunchedEffect(shouldLoadMore) {
          if (shouldLoadMore) {
            onLoadMore?.invoke()
          }
        }

        LazyColumn(
          state = listState,
          modifier = modifier
            .fillMaxSize()
            .testTag("video_feed_list"),
          contentPadding = contentPadding,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          if (!reauthBannerMessage.isNullOrBlank()) {
            item(key = "home_reauth_banner", contentType = "banner") {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("home_reauth_banner"),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Lock,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = reauthBannerMessage,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  if (onReauthorize != null) {
                    TextButton(
                      onClick = onReauthorize,
                      modifier = Modifier
                        .align(Alignment.End)
                        .testTag("home_reauth_button"),
                    ) {
                      Text(stringResource(R.string.action_reauthorize_google))
                    }
                  }
                }
              }
            }
          }

          if (feedState.sourceLabel.equals("Explore Topics", ignoreCase = true)
            || feedState.sourceLabel.equals("Trending", ignoreCase = true)
          ) {
            item(key = "feed_source_banner", contentType = "banner") {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("feed_topics_banner"),
              ) {
                Text(
                  text = if (feedState.sourceLabel.equals("Explore Topics", ignoreCase = true)) {
                    stringResource(R.string.label_source_explore_topics)
                  } else {
                    stringResource(R.string.label_source_trending)
                  },
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }
          }

          items(
            items = feedState.items,
            key = { it.videoId },
            contentType = { "video_card" },
          ) { item ->
            VideoCard(
              item = item,
              onClick = { onVideoClick(item, feedState.items) },
            )
          }

          if (feedState.isLoadingMore) {
            item(key = "loading_more_footer", contentType = "footer") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.label_loading_more),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun VideoCard(
  item: MediaItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val durationText = remember(item.durationMs, item.isLive) {
    if (item.isLive) null else Helpers.formatDurationMs(item.durationMs)
  }
  val imageRequest = remember(item.thumbnailUrl) {
    ImageRequest.Builder(context)
      .data(item.thumbnailUrl)
      .allowRgb565(true)
      .crossfade(false)
      .build()
  }

  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("video_card_${item.videoId}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        if (item.thumbnailUrl.isNotBlank()) {
          AsyncImage(
            model = imageRequest,
            contentDescription = stringResource(R.string.cd_video_thumbnail, item.title),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .size(48.dp)
              .align(Alignment.Center),
          )
        }

        if (item.isLive || (durationText != null && item.durationMs > 0L)) {
          Surface(
            color = if (item.isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(8.dp),
          ) {
            Text(
              text = if (item.isLive) stringResource(R.string.label_live) else durationText.orEmpty(),
              style = MaterialTheme.typography.labelSmall,
              color = if (item.isLive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = item.author,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (item.publishedText.isNotBlank()) {
            Text(
              text = "•",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = item.publishedText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun EmptyStateView(
  icon: ImageVector,
  title: String,
  description: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  secondaryActionLabel: String? = null,
  onSecondaryAction: (() -> Unit)? = null,
  isAuthAction: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .padding(16.dp)
            .size(32.dp),
        )
      }
      Spacer(Modifier.height(2.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.height(4.dp))
        Button(
          onClick = onAction,
          modifier = Modifier.testTag(if (isAuthAction) "reauthorize_action_button" else "empty_state_action_button"),
        ) {
          Icon(
            imageVector = if (isAuthAction) Icons.Outlined.Lock else Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(text = actionLabel)
        }
      }
      if (secondaryActionLabel != null && onSecondaryAction != null) {
        OutlinedButton(
          onClick = onSecondaryAction,
          modifier = Modifier.testTag("browse_without_signin_button"),
        ) {
          Text(text = secondaryActionLabel)
        }
      }
    }
  }
}
