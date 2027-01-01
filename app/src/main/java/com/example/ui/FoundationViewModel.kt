package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eclipsesource.v8.ModuleInfo as J2V8ModuleInfo
import com.github.angads25.filepicker.controller.StoragePathHelper
import com.github.angads25.filepicker.model.ModuleInfo as FilePickerModuleInfo
import com.github.vkay94.dtpv.DoubleTapConfig
import com.github.vkay94.dtpv.DoubleTapGestureState
import com.github.vkay94.dtpv.ModuleInfo as DtpvModuleInfo
import com.liskovsoft.appupdatechecker2.AppUpdateChecker
import com.liskovsoft.appupdatechecker2.ModuleInfo as UpdaterModuleInfo
import com.liskovsoft.sharedutils.ModuleInfo as SharedUtilsModuleInfo
import com.liskovsoft.sharedutils.helpers.Helpers
import com.r0adkll.slidr.SlidrDismissCalculator
import com.r0adkll.slidr.model.ModuleInfo as SlidrModuleInfo
import com.r0adkll.slidr.model.SlidrConfig
import io.github.aleixrodriala.sabr.ModuleInfo as SabrModuleInfo
import io.github.aleixrodriala.sabr.SabrFormatSelector
import io.github.aleixrodriala.sabr.SabrStreamFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ModuleDescriptor(
  val name: String,
  val packageName: String,
  val role: String,
  val compiled: Boolean = true,
)

@Immutable
data class DiagnosticCheck(
  val id: String,
  val label: String,
  val detail: String,
  val passed: Boolean,
)

@Immutable
data class FoundationUiState(
  val modules: List<ModuleDescriptor> = emptyList(),
  val checks: List<DiagnosticCheck> = emptyList(),
  val seekAccumulatedMs: Int = 0,
  val selectedMaxHeight: Int = 1080,
  val selectedFormatLabel: String = "1080p60",
  val isRunningChecks: Boolean = false,
)

class FoundationViewModel : ViewModel() {

  private val sampleFormats = listOf(
    SabrStreamFormat(160, "video/mp4", 256, 144, 30, 120_000, false, true),
    SabrStreamFormat(134, "video/mp4", 640, 360, 30, 650_000, false, true),
    SabrStreamFormat(298, "video/mp4", 1280, 720, 60, 2_200_000, false, true),
    SabrStreamFormat(299, "video/mp4", 1920, 1080, 60, 4_500_000, false, true),
    SabrStreamFormat(251, "audio/webm", 0, 0, 0, 160_000, true, true),
  )

  private val doubleTapState = DoubleTapGestureState(DoubleTapConfig())
  private var syntheticTapClockMs = 1_000L

  private val _uiState = MutableStateFlow(
    FoundationUiState(
      modules = loadModuleDescriptors(),
      selectedFormatLabel = resolveFormatLabel(1080),
    ),
  )
  val uiState: StateFlow<FoundationUiState> = _uiState.asStateFlow()

  init {
    runSelfChecks()
  }

  fun runSelfChecks() {
    if (_uiState.value.isRunningChecks) return
    _uiState.update { it.copy(isRunningChecks = true) }

    viewModelScope.launch(Dispatchers.Default) {
      val durationOk = Helpers.formatDurationMs(3_723_000L) == "1:02:03"
      val idOk = Helpers.sanitizeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ") == "dQw4w9WgXcQ"
      val updater = AppUpdateChecker(1, "1.0")
      val updateInfo = updater.evaluateRelease(2, "1.1.0", "Part 2", "https://example.invalid")
      val sizeOk = StoragePathHelper.formatBytes(1_572_864L) == "1.5 MB"
      val slideOk = SlidrDismissCalculator.shouldDismiss(450f, 1000f, 0f, SlidrConfig())
      val videoBest = SabrFormatSelector.selectBestVideo(sampleFormats, 720)
      val audioBest = SabrFormatSelector.selectBestAudio(sampleFormats)
      val sabrOk = videoBest != null && videoBest.height == 720 && audioBest != null && audioBest.itag == 251

      val results = listOf(
        DiagnosticCheck(
          id = "sharedutils_helpers",
          label = ":sharedutils Helpers",
          detail = "Duration=${Helpers.formatDurationMs(3_723_000L)} | ID parsed=$idOk",
          passed = durationOk && idOk,
        ),
        DiagnosticCheck(
          id = "appupdatechecker2",
          label = ":appupdatechecker2 SemVer",
          detail = "1.0 -> ${updateInfo.versionName} updateAvailable=${updateInfo.isUpdateAvailable}",
          passed = updateInfo.isUpdateAvailable,
        ),
        DiagnosticCheck(
          id = "filepicker_storage",
          label = ":filepicker-lib Storage",
          detail = "Formatted=${StoragePathHelper.formatBytes(1_572_864L)}",
          passed = sizeOk,
        ),
        DiagnosticCheck(
          id = "slidr_dismiss",
          label = ":slidableactivity Slidr",
          detail = "45% swipe dismiss=$slideOk",
          passed = slideOk,
        ),
        DiagnosticCheck(
          id = "sabr_selector",
          label = ":sabr-media3 Selector",
          detail = "Video=${videoBest?.label ?: "none"} | Audio=${audioBest?.label ?: "none"}",
          passed = sabrOk,
        ),
      )

      _uiState.update { it.copy(checks = results, isRunningChecks = false) }
    }
  }

  fun onSimulateDoubleTap(forward: Boolean) {
    syntheticTapClockMs += 300L
    val normalizedX = if (forward) 0.85f else 0.15f
    val accumulated = doubleTapState.onTap(normalizedX, syntheticTapClockMs)
    _uiState.update { it.copy(seekAccumulatedMs = accumulated) }
  }

  fun onResetDoubleTap() {
    doubleTapState.reset()
    _uiState.update { it.copy(seekAccumulatedMs = 0) }
  }

  fun onSelectMaxHeight(height: Int) {
    _uiState.update {
      it.copy(
        selectedMaxHeight = height,
        selectedFormatLabel = resolveFormatLabel(height),
      )
    }
  }

  private fun resolveFormatLabel(maxHeight: Int): String {
    return SabrFormatSelector.selectBestVideo(sampleFormats, maxHeight)?.label ?: "Auto"
  }

  private fun loadModuleDescriptors(): List<ModuleDescriptor> = listOf(
    ModuleDescriptor(
      name = SharedUtilsModuleInfo.MODULE_NAME,
      packageName = SharedUtilsModuleInfo.PACKAGE_NAME,
      role = SharedUtilsModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = UpdaterModuleInfo.MODULE_NAME,
      packageName = UpdaterModuleInfo.PACKAGE_NAME,
      role = UpdaterModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = J2V8ModuleInfo.MODULE_NAME,
      packageName = J2V8ModuleInfo.PACKAGE_NAME,
      role = J2V8ModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = FilePickerModuleInfo.MODULE_NAME,
      packageName = FilePickerModuleInfo.PACKAGE_NAME,
      role = FilePickerModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = DtpvModuleInfo.MODULE_NAME,
      packageName = DtpvModuleInfo.PACKAGE_NAME,
      role = DtpvModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = SlidrModuleInfo.MODULE_NAME,
      packageName = SlidrModuleInfo.PACKAGE_NAME,
      role = SlidrModuleInfo.ROLE,
    ),
    ModuleDescriptor(
      name = SabrModuleInfo.MODULE_NAME,
      packageName = SabrModuleInfo.PACKAGE_NAME,
      role = SabrModuleInfo.ROLE,
    ),
  )
}
