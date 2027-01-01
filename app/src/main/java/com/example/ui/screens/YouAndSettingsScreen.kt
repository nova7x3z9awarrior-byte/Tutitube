package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.state.NewTubeUiState
import io.github.aleixrodriala.newtube.services.remote.TvRemotePairingClient

private val QUALITY_CHOICES = listOf(360, 720, 1080)

@Composable
fun YouAndSettingsScreen(
  state: NewTubeUiState,
  appVersionCode: Int,
  appVersionName: String,
  onRequestDeviceCode: (String) -> Unit,
  onSignOut: () -> Unit,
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
  var clientIdInput by remember { mutableStateOf("") }
  var tvCodeInput by remember { mutableStateOf("") }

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
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.section_account), style = MaterialTheme.typography.titleMedium)
          }

          if (state.account != null) {
            Text(state.account.displayName, style = MaterialTheme.typography.titleSmall)
            Text(state.account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
              Text(stringResource(R.string.action_sign_out))
            }
          } else {
            OutlinedTextField(
              value = clientIdInput,
              onValueChange = { clientIdInput = it },
              label = { Text(stringResource(R.string.label_oauth_client_id)) },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("oauth_client_id_input"),
            )
            Button(
              onClick = { onRequestDeviceCode(clientIdInput) },
              enabled = !state.isAuthLoading && clientIdInput.isNotBlank(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("request_device_code_button"),
            ) {
              Text(stringResource(R.string.action_request_code))
            }
            state.deviceCode?.let { dc ->
              Text(
                text = stringResource(R.string.label_open_url_hint, dc.userCode, dc.verificationUrl),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            state.authMessage?.let { msg ->
              Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
          }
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
