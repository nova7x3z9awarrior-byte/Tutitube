package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.state.AuthUiState
import com.example.ui.state.NewTubeUiState
import com.liskovsoft.sharedutils.helpers.Helpers
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient

private val QUALITY_CHOICES = listOf(360, 720, 1080)

@Composable
fun YouAndSettingsScreen(
  state: NewTubeUiState,
  appVersionCode: Int,
  appVersionName: String,
  onStartGoogleSignIn: () -> Unit,
  onCancelGoogleSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onShowMessage: (String) -> Unit,
  onPairTv: (String) -> Unit,
  onToggleHideShorts: (Boolean) -> Unit,
  onToggleSponsorBlock: (Boolean) -> Unit,
  onToggleDeArrow: (Boolean) -> Unit,
  onToggleRyd: (Boolean) -> Unit,
  onSelectMaxQuality: (Int) -> Unit,
  onCheckUpdates: (Int, String) -> Unit,
  onOpenDiagnostics: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var tvCodeInput by remember { mutableStateOf("") }
  val context = LocalContext.current
  val copiedMsg = stringResource(R.string.label_code_copied)

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("you_settings_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "account_card") {
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.section_account), style = MaterialTheme.typography.titleMedium)
          }

          GoogleAccountSection(
            authState = state.authState,
            onStartSignIn = onStartGoogleSignIn,
            onCancelSignIn = onCancelGoogleSignIn,
            onSignOut = onSignOut,
            onOpenVerificationUrl = { url -> openSafeHttpsUrl(context, url) },
            onCopyCode = { code ->
              val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText("Google device code", code))
              onShowMessage(copiedMsg)
            },
          )
        }
      }
    }

    item(key = "tv_pairing_card") {
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.section_tv_pairing), style = MaterialTheme.typography.titleMedium)
          }
          OutlinedTextField(
            value = tvCodeInput,
            onValueChange = { raw ->
              val digits = raw.filter { it.isDigit() }.take(12)
              tvCodeInput = if (digits.length == 12) {
                TvRemotePairingClient.formatPairingCode(digits)
              } else {
                digits
              }
            },
            label = { Text(stringResource(R.string.label_tv_code)) },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("tv_code_input"),
          )
          Button(
            onClick = { onPairTv(tvCodeInput) },
            enabled = !state.isTvPairingLoading && tvCodeInput.count { it.isDigit() } == 12,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pair_tv_button"),
          ) {
            Text(stringResource(R.string.action_pair_tv))
          }
          state.pairedTvDevice?.let { device ->
            Text(
              text = stringResource(R.string.label_paired_tv, device.deviceName),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
          state.tvPairingMessage?.let { msg ->
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item(key = "playback_settings_card") {
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.section_playback_settings), style = MaterialTheme.typography.titleMedium)
          }
          SettingsToggleRow(
            label = stringResource(R.string.label_hide_shorts),
            checked = state.settings.hideShorts,
            onCheckedChange = onToggleHideShorts,
            testTag = "toggle_hide_shorts",
          )
          SettingsToggleRow(
            label = stringResource(R.string.label_sponsorblock),
            checked = state.settings.sponsorBlockEnabled,
            onCheckedChange = onToggleSponsorBlock,
            testTag = "toggle_sponsorblock",
          )
          SettingsToggleRow(
            label = stringResource(R.string.label_dearrow),
            checked = state.settings.deArrowEnabled,
            onCheckedChange = onToggleDeArrow,
            testTag = "toggle_dearrow",
          )
          SettingsToggleRow(
            label = stringResource(R.string.label_ryd),
            checked = state.settings.rydEnabled,
            onCheckedChange = onToggleRyd,
            testTag = "toggle_ryd",
          )
          Text(
            text = stringResource(R.string.label_default_quality),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUALITY_CHOICES.forEach { q ->
              FilterChip(
                selected = state.settings.maxQualityHeight == q,
                onClick = { onSelectMaxQuality(q) },
                label = { Text("${q}p") },
                modifier = Modifier.testTag("settings_quality_${q}p"),
              )
            }
          }
        }
      }
    }

    item(key = "about_card") {
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.SystemUpdateAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.section_about), style = MaterialTheme.typography.titleMedium)
          }
          OutlinedButton(
            onClick = { onCheckUpdates(appVersionCode, appVersionName) },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("check_updates_button"),
          ) {
            Text(stringResource(R.string.action_check_updates))
          }
          state.updateStatusMessage?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
          }
          Button(
            onClick = onOpenDiagnostics,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("open_diagnostics_button"),
          ) {
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.action_open_diagnostics))
          }
        }
      }
    }
  }
}

@Composable
private fun GoogleAccountSection(
  authState: AuthUiState,
  onStartSignIn: () -> Unit,
  onCancelSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onOpenVerificationUrl: (String) -> Unit,
  onCopyCode: (String) -> Unit,
) {
  when (authState) {
    is AuthUiState.SignedOut -> {
      Text(
        text = stringResource(R.string.label_auth_signed_out_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("connect_google_account_button"),
      ) {
        Text(stringResource(R.string.action_connect_google))
      }
    }

    is AuthUiState.FetchingConfig -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("auth_fetching_config"),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
          text = stringResource(R.string.label_auth_fetching_config),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }

    is AuthUiState.ConfigurationError -> {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("auth_config_error_notice"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.error_title_config),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = authState.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("retry_google_auth_button"),
      ) {
        Text(stringResource(R.string.action_try_again))
      }
    }

    is AuthUiState.MissingConfiguration -> {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("auth_missing_config_notice"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.label_auth_missing_config_title),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.label_auth_missing_config_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    is AuthUiState.RequestingDeviceCode -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("auth_requesting_code"),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
          text = stringResource(R.string.label_auth_requesting_code),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }

    is AuthUiState.DeviceCodeReady -> {
      Text(
        text = stringResource(R.string.label_auth_enter_code_step),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("auth_device_code_box"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = authState.userCode,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(
            onClick = { onCopyCode(authState.userCode) },
            modifier = Modifier.testTag("copy_device_code_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.ContentCopy,
              contentDescription = stringResource(R.string.cd_copy_code),
            )
          }
        }
      }
      Text(
        text = authState.verificationUrl,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
      )
      Button(
        onClick = { onOpenVerificationUrl(authState.verificationUrl) },
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("open_google_auth_page_button"),
      ) {
        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_open_google_auth))
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Text(
            text = stringResource(R.string.label_auth_waiting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = stringResource(
            R.string.label_auth_expires_in,
            Helpers.formatDurationMs(authState.remainingSeconds * 1_000L),
          ),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      OutlinedButton(
        onClick = onCancelSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("cancel_google_auth_button"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    }

    is AuthUiState.Authorized -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("auth_authorized_account"),
      ) {
        if (authState.account.avatarUrl.isNotBlank()) {
          AsyncImage(
            model = authState.account.avatarUrl,
            contentDescription = stringResource(R.string.cd_account_avatar),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = authState.account.displayName.ifBlank { stringResource(R.string.label_auth_connected) },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (authState.account.email.isNotBlank()) {
            Text(
              text = authState.account.email,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      OutlinedButton(
        onClick = onSignOut,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("sign_out_button"),
      ) {
        Text(stringResource(R.string.action_sign_out))
      }
    }

    is AuthUiState.ReauthorizationRequired -> {
      val preserved = authState.account
      if (preserved != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_reauth_account"),
        ) {
          if (preserved.avatarUrl.isNotBlank()) {
            AsyncImage(
              model = preserved.avatarUrl,
              contentDescription = stringResource(R.string.cd_account_avatar),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape),
            )
          } else {
            Icon(
              imageVector = Icons.Outlined.AccountCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = preserved.displayName.ifBlank { stringResource(R.string.label_auth_connected) },
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (preserved.email.isNotBlank()) {
              Text(
                text = preserved.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("auth_reauth_notice"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.label_auth_reauth_title),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = authState.reason.ifBlank { stringResource(R.string.label_auth_reauth_default_reason) },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("reauthorize_google_button"),
      ) {
        Text(stringResource(R.string.action_reauthorize_google))
      }
      OutlinedButton(
        onClick = onSignOut,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("sign_out_button"),
      ) {
        Text(stringResource(R.string.action_sign_out))
      }
    }

    is AuthUiState.CodeExpired -> {
      Text(
        text = stringResource(R.string.label_auth_expired),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("retry_google_auth_button"),
      ) {
        Text(stringResource(R.string.action_try_again))
      }
    }

    is AuthUiState.AccessDenied -> {
      Text(
        text = authState.message.ifBlank { stringResource(R.string.label_auth_access_denied) },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("retry_google_auth_button"),
      ) {
        Text(stringResource(R.string.action_try_again))
      }
    }

    is AuthUiState.Failed -> {
      Text(
        text = authState.message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Button(
        onClick = onStartSignIn,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("retry_google_auth_button"),
      ) {
        Text(stringResource(R.string.action_try_again))
      }
    }

    is AuthUiState.SigningOut -> {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
          text = stringResource(R.string.label_auth_signing_out),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
  }
}

private fun openSafeHttpsUrl(context: Context, rawUrl: String) {
  val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return
  if (!uri.scheme.equals("https", ignoreCase = true)) {
    return
  }
  runCatching {
    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }
}

@Composable
private fun SettingsToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
