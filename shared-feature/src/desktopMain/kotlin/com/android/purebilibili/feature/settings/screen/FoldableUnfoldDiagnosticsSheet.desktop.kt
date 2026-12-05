package com.android.purebilibili.feature.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.foldable.LocalFoldableHingeMotion
import com.android.purebilibili.core.ui.foldable.formatFoldableHingeDiagnosticsReport
import com.android.purebilibili.core.ui.foldable.rememberDetectedFoldableFormFactor
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.settings.copyTextToPlatformClipboard
import com.android.purebilibili.feature.settings.currentPlatformDeviceHardwareInfo
import com.android.purebilibili.feature.settings.featureString
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberPlatformHostHardwareAccelerated

@Composable
internal actual fun rememberFoldableDiagnosticsEntrySubtitle(): String =
    rememberFeatureString("animation_foldable_unfold_diag_entry_subtitle")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun FoldableUnfoldDiagnosticsSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val motionState = LocalFoldableHingeMotion.current
    val display = adaptiveInfo.displayContext
    val formFactor = rememberDetectedFoldableFormFactor(adaptiveInfo)
    val hwInfo = currentPlatformDeviceHardwareInfo()
    val hwAccelerated = rememberPlatformHostHardwareAccelerated()
    val copiedToastText = rememberFeatureString("animation_foldable_unfold_diag_copied")

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(
                text = rememberFeatureString("animation_foldable_unfold_diag_sheet_title"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            AppText(
                text = rememberFeatureString(
                    "animation_foldable_unfold_diag_sheet_subtitle",
                    hwInfo.manufacturer,
                    hwInfo.model,
                    hwInfo.sdkInt,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${display.foldableDisplayRole} · $formFactor · ${display.currentWindowWidthDp}×${display.currentWindowHeightDp}dp",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = featureString("animation_foldable_unfold_diag_sensor_missing"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppOutlinedButton(
                    onClick = {
                        val telemetry = motionState?.telemetry
                        val diagnostics = motionState?.diagnosticsState?.value
                        val report = formatFoldableHingeDiagnosticsReport(
                            manufacturer = hwInfo.manufacturer,
                            model = hwInfo.model,
                            androidRelease = hwInfo.osRelease,
                            sdkInt = hwInfo.sdkInt,
                            displayRole = display.foldableDisplayRole,
                            formFactor = formFactor,
                            posture = adaptiveInfo.posture,
                            displayRotation = display.displayRotation,
                            windowWidthDp = display.currentWindowWidthDp,
                            windowHeightDp = display.currentWindowHeightDp,
                            hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation,
                            hingeBoundsText = null,
                            activeSensorName = diagnostics?.activeSensorName,
                            isStandardSensor = diagnostics?.isStandardSensor == true,
                            isCoarseSensor = diagnostics?.isCoarseSensor == true,
                            latestAngleDegrees = diagnostics?.latestAngleDegrees,
                            shadersReady = diagnostics?.shadersReady == true,
                            isHardwareAccelerated = hwAccelerated,
                            candidateSummaries = emptyList(),
                            gateSummary = telemetry?.gateSummaryProvider?.invoke() ?: "desktop_simulation_only",
                            sensorRegistered = false,
                            maxObservedTiltDegrees = telemetry?.maxObservedTiltDegrees ?: 0f,
                            appliedRenderFrames = telemetry?.appliedRenderFrames ?: 0L,
                            maxAppliedTiltDegrees = telemetry?.maxAppliedTiltDegrees ?: 0f,
                            lastAppliedGeometry = telemetry?.lastAppliedGeometry,
                            shaderError = telemetry?.shaderError,
                            eventSummary = telemetry?.formatEventSummary().orEmpty(),
                            lifecycleSummary = telemetry?.formatLifecycleSummary().orEmpty(),
                            renderBlockSummary = telemetry?.formatRenderBlockSummary().orEmpty(),
                        )
                        if (copyTextToPlatformClipboard(context, "FoldableHingeDiagnostics", report)) {
                            PlatformToastBridge.show(context, copiedToastText)
                        }
                    },
                ) {
                    AppText(rememberFeatureString("animation_foldable_unfold_diag_copy_full"))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
