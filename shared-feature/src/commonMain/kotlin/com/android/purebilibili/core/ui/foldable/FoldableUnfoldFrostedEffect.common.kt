package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.AppFoldableDisplayRole
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
expect fun Modifier.foldablePaneFallbackFrostedEffect(
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity = FoldableUnfoldFrostIntensity.STANDARD,
    isDarkTheme: Boolean = false,
    liquidGlassEnabled: Boolean = false,
    enabled: Boolean = true,
): Modifier

@Composable
expect fun rememberDetectedFoldableFormFactor(
    adaptiveInfo: AppWindowAdaptiveInfo,
): FoldableFormFactor

@Composable
expect fun rememberFoldableUnfoldEffectSupported(
    adaptiveInfo: AppWindowAdaptiveInfo,
): Boolean

/**
 * 设置页实时交互预览专用 Modifier：支持设备驱动运行期 AGSL 着色器，桌面端提供等效磨砂折痕预览降级。
 */
@Composable
expect fun Modifier.foldableUnfoldPreviewEffect(
    hingeAngleProvider: () -> Float,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    formFactor: FoldableFormFactor = FoldableFormFactor.BOOK,
): Modifier

internal data class FoldableUnfoldPreviewState(
    val isFlip: Boolean,
    val paneSide: Float,
    val tiltDegrees: Float,
)

internal fun resolveFoldableUnfoldPreviewState(
    hingeAngleDegrees: Float,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    formFactor: FoldableFormFactor,
): FoldableUnfoldPreviewState {
    val isFlip = formFactor == FoldableFormFactor.FLIP
    val paneSide = when (foldMode) {
        FoldableUnfoldFoldMode.SYMMETRIC -> 0f
        FoldableUnfoldFoldMode.SINGLE_LEFT -> -1f
        FoldableUnfoldFoldMode.SINGLE_RIGHT -> 1f
        FoldableUnfoldFoldMode.AUTO -> if (isFlip) -1f else 1f
    }
    val swapDegrees = if (isFlip) {
        FOLDABLE_UNFOLD_FLIP_DEFAULT_SWAP_DEGREES
    } else {
        FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES
    }
    val tilt = resolveFoldableUnfoldTargetTiltDegrees(
        hingeAngleDegrees = hingeAngleDegrees,
        displayRole = AppFoldableDisplayRole.Inner,
        isHingeMoving = true,
        intensity = intensity,
        swapHingeDegrees = swapDegrees,
        isSinglePaneMoving = paneSide != 0f,
        formFactor = formFactor,
        foldPosture = if (isFlip &&
            hingeAngleDegrees in FOLDABLE_UNFOLD_HOVER_ZONE_MIN_DEGREES..FOLDABLE_UNFOLD_HOVER_ZONE_MAX_DEGREES
        ) {
            AppFoldPosture.Tabletop
        } else {
            AppFoldPosture.None
        },
        angularSpeedDps = 20f,
    )
    return FoldableUnfoldPreviewState(
        isFlip = isFlip,
        paneSide = paneSide,
        tiltDegrees = tilt,
    )
}

@Immutable
data class FoldableHingeDiagnostics(
    val activeSensorName: String? = null,
    val isStandardSensor: Boolean = false,
    val isCoarseSensor: Boolean = false,
    val latestAngleDegrees: Int? = null,
    val shadersReady: Boolean = false,
    val candidateSummaries: List<String> = emptyList(),
)

data class FoldableHostGateSnapshot(
    val userEnabled: Boolean = true,
    val supported: Boolean = false,
    val reduceMotion: Boolean = false,
    val isPipMode: Boolean = false,
    val isMultiWindow: Boolean = false,
    val hasActiveSurfaceView: Boolean = false,
    val forceLowBlurBudget: Boolean = false,
    val shadersReady: Boolean = false,
    val isHardwareAccelerated: Boolean = true,
) {
    fun formatSummary(): String =
        "user=$userEnabled,supported=$supported,reduceMotion=$reduceMotion," +
            "pip=$isPipMode,multiWin=$isMultiWindow,surfaceView=$hasActiveSurfaceView,lowBlur=$forceLowBlurBudget"
}

/**
 * 纯普通内存遥测容器（不触发任何 Compose Snapshot 订阅或重组），
 * 仅在打开折叠屏诊断面板或复制报告时读取，零运行时性能开销。
 */
class FoldableHingeDiagnosticTelemetry {
    @Volatile var shaderError: String? = null
    @Volatile var sensorRegistered: Boolean = false
    @Volatile var sensorRegistrationError: String? = null
    @Volatile var gyroRegistered: Boolean = false
    @Volatile var gyroEventCount: Long = 0L
    @Volatile var totalRawHingeEvents: Long = 0L
    @Volatile var movedHingeEvents: Long = 0L
    @Volatile var baselineHingeEvents: Long = 0L
    @Volatile var rejectedHingeEvents: Long = 0L
    @Volatile var lastRejectedRawAngle: Float? = null
    @Volatile var candidateDroppedEvents: Long = 0L
    @Volatile var roleTransitionCount: Int = 0
    @Volatile var postureTransitionCount: Int = 0
    @Volatile var fallbackPulseCount: Int = 0
    @Volatile var lifecycleStartCount: Int = 0
    @Volatile var lifecycleStopCount: Int = 0
    @Volatile var maxObservedTiltDegrees: Float = 0f
    @Volatile var appliedRenderFrames: Long = 0L
    @Volatile var maxAppliedTiltDegrees: Float = 0f
    @Volatile var lastAppliedGeometry: String? = null
    @Volatile var renderBlockedByLowBlurCount: Long = 0L
    @Volatile var renderBlockedBySurfaceViewCount: Long = 0L
    @Volatile var renderBlockedByMultiWinCount: Long = 0L
    @Volatile var renderBlockedByPipCount: Long = 0L
    @Volatile var renderBlockedByHwAccelCount: Long = 0L
    @Volatile var candidateSnapshotProvider: () -> List<String> = { emptyList() }
    @Volatile var candidateCountProvider: () -> Int = { 0 }
    @Volatile var gateSnapshotProvider: () -> FoldableHostGateSnapshot = { FoldableHostGateSnapshot() }
    @Volatile var gateSummaryProvider: () -> String = { gateSnapshotProvider().formatSummary() }

    fun recordTilt(tiltDegrees: Float) {
        if (tiltDegrees.isFinite() && tiltDegrees > maxObservedTiltDegrees) {
            maxObservedTiltDegrees = tiltDegrees
        }
    }

    fun recordRenderBlocked(gates: FoldableHostGateSnapshot) {
        if (!gates.isHardwareAccelerated) renderBlockedByHwAccelCount += 1L
        if (gates.isPipMode) renderBlockedByPipCount += 1L
        if (gates.isMultiWindow) renderBlockedByMultiWinCount += 1L
        if (gates.hasActiveSurfaceView) renderBlockedBySurfaceViewCount += 1L
        if (gates.forceLowBlurBudget) renderBlockedByLowBlurCount += 1L
    }

    fun recordRenderEffectApplied(
        tiltDegrees: Float,
        hingePosPx: Float,
        paneSide: Float,
        isHorizontal: Boolean,
        maxBlurRadiusPx: Float,
    ) {
        appliedRenderFrames += 1L
        if (tiltDegrees.isFinite() && tiltDegrees > maxAppliedTiltDegrees) {
            maxAppliedTiltDegrees = tiltDegrees
        }
        lastAppliedGeometry =
            "hinge=${hingePosPx.roundToInt()}px,side=${paneSide.roundToInt()}," +
                "horiz=$isHorizontal,maxR=${maxBlurRadiusPx.roundToInt()}px"
    }

    fun formatEventSummary(): String =
        "raw=$totalRawHingeEvents,moved=$movedHingeEvents,baseline=$baselineHingeEvents," +
            "rejected=$rejectedHingeEvents${lastRejectedRawAngle?.let { "(last=${formatOneDecimal(it)})" }.orEmpty()}," +
            "dropped=$candidateDroppedEvents,fallbackPulses=$fallbackPulseCount"

    fun formatLifecycleSummary(): String =
        "starts=$lifecycleStartCount,stops=$lifecycleStopCount," +
            "roleSwaps=$roleTransitionCount,postureChanges=$postureTransitionCount"

    fun formatRenderBlockSummary(): String =
        "lowBlur=$renderBlockedByLowBlurCount,surfaceView=$renderBlockedBySurfaceViewCount," +
            "multiWin=$renderBlockedByMultiWinCount,pip=$renderBlockedByPipCount,hwAccel=$renderBlockedByHwAccelCount"
}

private fun formatOneDecimal(value: Float): String {
    if (!value.isFinite()) return value.toString()
    val tenths = (value * 10f).roundToInt()
    val sign = if (tenths < 0) "-" else ""
    val absTenths = abs(tenths)
    return "$sign${absTenths / 10}.${absTenths % 10}"
}

@Stable
class FoldableHingeMotionState(
    val tiltDegreesState: State<Float>,
    val progressState: State<Float>,
    val autoMovingPhysicalSideState: State<Int?>,
    val paneBlurAllowedState: State<Boolean>,
    val learnedFoldSplitsLongState: State<Boolean?>,
    val formFactorState: State<FoldableFormFactor>,
    val displayRoleState: State<AppFoldableDisplayRole>,
    val rootFrostedEffectActiveProvider: () -> Boolean,
    val shouldPauseBackdropState: State<Boolean>,
    val diagnosticsState: State<FoldableHingeDiagnostics>,
    val telemetry: FoldableHingeDiagnosticTelemetry,
    val triggerDiagnosticTestPulse: () -> Unit = {},
)

val LocalFoldableHingeMotion =
    staticCompositionLocalOf<FoldableHingeMotionState?> { null }

val LocalFoldableHingeDiagnosticsTelemetry =
    staticCompositionLocalOf<FoldableHingeDiagnosticTelemetry?> { null }

/**
 * 折叠瞬态期间协同暂停底层 Chrome Backdrop 重录制，避免全屏 AGSL 磨砂与底层双层实时模糊叠跑抢占 GPU 帧预算；
 * 仅由本轻量边界消费 [FoldableHingeMotionState.shouldPauseBackdropState]，避免根部 Activity 整树重组。
 */
@Composable
fun ProvideFoldableBackdropRecordingGate(
    motionState: FoldableHingeMotionState?,
    content: @Composable () -> Unit,
) {
    val parentPaused = LocalFoldableChromeBackdropPaused.current
    val paused = motionState?.shouldPauseBackdropState?.value == true
    CompositionLocalProvider(
        LocalFoldableChromeBackdropPaused provides (parentPaused || paused),
        content = content,
    )
}
