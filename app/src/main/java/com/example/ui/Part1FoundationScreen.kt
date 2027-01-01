package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

private data class RoadmapStage(
  val titleRes: Int,
  val descRes: Int,
  val complete: Boolean,
)

private val QUALITY_OPTIONS = listOf(360, 720, 1080)

@Composable
fun Part1FoundationScreen(
  state: FoundationUiState,
  onRunChecks: () -> Unit,
  onSimulateDoubleTap: (Boolean) -> Unit,
  onResetDoubleTap: () -> Unit,
  onSelectMaxHeight: (Int) -> Unit,
) {
  val roadmap = remember {
    listOf(
      RoadmapStage(R.string.roadmap_p1_title, R.string.roadmap_p1_desc, true),
      RoadmapStage(R.string.roadmap_p2_title, R.string.roadmap_p2_desc, false),
      RoadmapStage(R.string.roadmap_p3_title, R.string.roadmap_p3_desc, false),
      RoadmapStage(R.string.roadmap_p4_title, R.string.roadmap_p4_desc, false),
    )
  }
  val passedCount = remember(state.checks) { state.checks.count { it.passed } }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp)
          .testTag("part1_foundation_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "hero") {
          HeroHeaderCard(
            activeModules = state.modules.size,
            passedChecks = passedCount,
            totalChecks = state.checks.size,
            onRunChecks = onRunChecks,
          )
        }

        item(key = "interactive_lab") {
          InteractiveChecksCard(
            seekAccumulatedMs = state.seekAccumulatedMs,
            selectedMaxHeight = state.selectedMaxHeight,
            selectedFormatLabel = state.selectedFormatLabel,
            onSimulateDoubleTap = onSimulateDoubleTap,
            onResetDoubleTap = onResetDoubleTap,
            onSelectMaxHeight = onSelectMaxHeight,
          )
        }

        item(key = "section_diagnostics") {
          Text(
            text = stringResource(R.string.section_diagnostics),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp),
          )
        }

        items(
          items = state.checks,
          key = { it.id },
          contentType = { "diagnostic_check" },
        ) { check ->
          DiagnosticCheckRow(check = check)
        }

        item(key = "section_modules") {
          Text(
            text = stringResource(R.string.section_modules),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp),
          )
        }

        items(
          items = state.modules,
          key = { it.name },
          contentType = { "module_card" },
        ) { module ->
          ModuleCard(module = module)
        }

        item(key = "section_roadmap") {
          Text(
            text = stringResource(R.string.section_roadmap),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp),
          )
        }

        items(
          items = roadmap,
          key = { it.titleRes },
          contentType = { "roadmap_stage" },
        ) { stage ->
          RoadmapCard(stage = stage)
        }

        item(key = "source_note") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp, bottom = 12.dp),
          ) {
            Text(
              text = stringResource(R.string.note_upstream_source),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HeroHeaderCard(
  activeModules: Int,
  passedChecks: Int,
  totalChecks: Int,
  onRunChecks: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val surface = MaterialTheme.colorScheme.surface
  val heroBrush = remember(primaryContainer, surface) {
    Brush.linearGradient(colors = listOf(primaryContainer, surface))
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(heroBrush)
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.cd_app_logo),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(30.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Surface(
            color = primary.copy(alpha = 0.2f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = stringResource(R.string.part1_badge),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.part1_headline),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Text(
        text = stringResource(R.string.part1_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StatPill(
          icon = Icons.Rounded.Memory,
          label = stringResource(R.string.label_modules_count, activeModules, activeModules),
          modifier = Modifier.weight(1f),
        )
        StatPill(
          icon = Icons.Rounded.Verified,
          label = stringResource(R.string.label_checks_passed, passedChecks, totalChecks),
          modifier = Modifier.weight(1f),
        )
      }

      Button(
        onClick = onRunChecks,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("run_checks_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = stringResource(R.string.action_run_checks))
      }
    }
  }
}

@Composable
private fun StatPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = MaterialTheme.shapes.small,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun InteractiveChecksCard(
  seekAccumulatedMs: Int,
  selectedMaxHeight: Int,
  selectedFormatLabel: String,
  onSimulateDoubleTap: (Boolean) -> Unit,
  onResetDoubleTap: () -> Unit,
  onSelectMaxHeight: (Int) -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.label_double_tap_sim),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${if (seekAccumulatedMs > 0) "+" else ""}${seekAccumulatedMs / 1000}s",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { onSimulateDoubleTap(false) },
          modifier = Modifier
            .weight(1f)
            .testTag("simulate_rewind_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FastRewind,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.label_rewind_10s))
        }
        OutlinedButton(
          onClick = { onSimulateDoubleTap(true) },
          modifier = Modifier
            .weight(1f)
            .testTag("simulate_forward_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FastForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.label_forward_10s))
        }
        IconButton(
          onClick = onResetDoubleTap,
          modifier = Modifier.testTag("reset_seek_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = stringResource(R.string.action_reset_seek),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.label_quality_cap),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = selectedFormatLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QUALITY_OPTIONS.forEach { height ->
          FilterChip(
            selected = selectedMaxHeight == height,
            onClick = { onSelectMaxHeight(height) },
            label = { Text("${height}p") },
            modifier = Modifier.testTag("quality_chip_${height}p"),
          )
        }
      }
    }
  }
}

@Composable
private fun DiagnosticCheckRow(check: DiagnosticCheck) {
  Card(
    shape = MaterialTheme.shapes.small,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (check.passed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
        contentDescription = stringResource(
          if (check.passed) R.string.cd_check_passed else R.string.cd_check_failed,
        ),
        tint = if (check.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = check.label,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = check.detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun ModuleCard(module: ModuleDescriptor) {
  Card(
    shape = MaterialTheme.shapes.small,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .padding(top = 5.dp)
          .size(10.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.secondary),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = module.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = stringResource(R.string.status_compiled),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = module.packageName,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = module.role,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun RoadmapCard(stage: RoadmapStage) {
  Card(
    shape = MaterialTheme.shapes.small,
    colors = CardDefaults.cardColors(
      containerColor = if (stage.complete) {
        MaterialTheme.colorScheme.surface
      } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
      },
    ),
    border = BorderStroke(
      width = 1.dp,
      color = if (stage.complete) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
      } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
      },
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (stage.complete) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
        contentDescription = null,
        tint = if (stage.complete) {
          MaterialTheme.colorScheme.secondary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
          .padding(top = 2.dp)
          .size(20.dp),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(stage.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = stringResource(if (stage.complete) R.string.status_active else R.string.status_pending),
            style = MaterialTheme.typography.labelSmall,
            color = if (stage.complete) {
              MaterialTheme.colorScheme.secondary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
        Text(
          text = stringResource(stage.descRes),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
