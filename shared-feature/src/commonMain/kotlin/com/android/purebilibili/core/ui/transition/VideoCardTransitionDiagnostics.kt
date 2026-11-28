package com.android.purebilibili.core.ui.transition

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.PerformanceTraceHooks
import com.android.purebilibili.core.platform.PlatformAtomicLong
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.PlatformPerfTrace

/** Perfetto counters are cumulative, so a SettledHidden interval must have a zero delta. */
object VideoCardTransitionDiagnostics {
    /** 仅记录实际发生的同步工作；没有帧循环，耗时不包含异步 GPU 完成时间。 */
    fun <T> measureWork(stage: String, detail: () -> String = { "" }, block: () -> T): T {
        val logging = CoreFeatureRuntime.isDebugBuild
        val tracing = PlatformPerfTrace.isEnabled()
        val capture = PerformanceTraceHooks.beginNavigationWork(stage)
        if (!logging && !tracing && capture == null) return block()
        val startedNs = PlatformPerfTrace.monotonicNanos()
        if (tracing) PlatformPerfTrace.beginSection("video.transition.$stage")
        try {
            return block()
        } finally {
            if (tracing) PlatformPerfTrace.endSection()
            capture?.let(PerformanceTraceHooks.finishNavigationWork)
            if (logging) {
                val elapsedUs = (PlatformPerfTrace.monotonicNanos() - startedNs) / 1_000L
                PlatformLog.d(
                    "VideoReturnWork",
                    "monotonic_ns=$startedNs stage=$stage elapsed_us=$elapsedUs " +
                        "thread=${PlatformPerfTrace.currentThreadName()} ${detail()}",
                )
            }
        }
    }

    private val snapshotRecords = PlatformAtomicLong()
    private val blurEffectUpdates = PlatformAtomicLong()
    private val sourceLayerDraws = PlatformAtomicLong()
    private val navBackdropDraws = PlatformAtomicLong()
    private val returnFallbacks = PlatformAtomicLong()
    private var lastState: VideoCardTransitionSettleState? = null
    private var ownership = "UNKNOWN"
    private var liveSurfaceEnabled: Boolean? = null
    private const val TAG = "VideoCardMotion"

    /** 返回落点降级为普通退出或原地淡出时记录一次原因与计数，不进入逐帧路径。 */
    fun onReturnFallback(engine: String, reason: String, detail: () -> String = { "" }) {
        val count = returnFallbacks.incrementAndGet()
        setCounter("bili.video_card.return_fallbacks", count)
        if (!CoreFeatureRuntime.isDebugBuild) return
        val extra = detail()
        val message = buildString {
            append("phase=RETURN_FALLBACK engine=").append(engine)
            append(" reason=").append(reason)
            append(" count=").append(count)
            if (extra.isNotEmpty()) append(' ').append(extra)
        }
        PlatformLog.d(TAG, message)
    }

    /** 只在点击解析失败时记录一次，区分未测量与来源身份失配；不进入逐帧路径。 */
    fun onSourceGeometryRejected(sourceKey: String?, recordedSourceKey: String?, hasRecordedBounds: Boolean) {
        if (!CoreFeatureRuntime.isDebugBuild) return
        val reason = when {
            !hasRecordedBounds -> "missing_bounds"
            sourceKey != recordedSourceKey -> "source_identity_mismatch"
            else -> "unusable_bounds"
        }
        val message = "phase=SOURCE_FALLBACK reason=$reason source_key=$sourceKey recorded_key=$recordedSourceKey"
        PlatformLog.d(TAG, message)
    }

    fun onOwnershipChanged(value: VideoCardReturnCoverOwnership, liveSurface: Boolean) {
        ownership = value.name
        liveSurfaceEnabled = liveSurface
    }

    /** Boundary records carry CLOCK_MONOTONIC timestamps, matching gfxinfo's IntendedVsync. */
    fun onMotionPhase(
        state: VideoCardTransitionSettleState,
        spec: VideoHeroMotionSpec,
        sourceLayout: VideoCardSourceLayout,
        configuration: String,
    ) {
        val phase = when (state) {
            VideoCardTransitionSettleState.AutoEnter -> "OPENING"
            VideoCardTransitionSettleState.AutoReturn -> if (
                lastState == VideoCardTransitionSettleState.InteractiveSeek
            ) "PredictiveCommit" else "RETURNING"
            VideoCardTransitionSettleState.CancelRestore -> "PredictiveCancel"
            else -> state.name.uppercase()
        }
        lastState = state
        setCounter("bili.video_card.phase", state.ordinal.toLong())
        if (!CoreFeatureRuntime.isDebugBuild) return
        val duration = if (state == VideoCardTransitionSettleState.AutoEnter) {
            spec.enterDurationMillis
        } else if (state == VideoCardTransitionSettleState.CancelRestore) {
            spec.cancelDurationMillis
        } else spec.returnDurationMillis
        val message = "monotonic_ns=${PlatformPerfTrace.monotonicNanos()} phase=$phase " +
            "curve_id=hero_v1 resolved_duration=$duration source_layout=${sourceLayout.name} " +
            "ownership=$ownership live_surface=$liveSurfaceEnabled $configuration " +
            "blur_effect_updates=${blurEffectUpdates.get()} " +
            "snapshot_records=${snapshotRecords.get()} nav_backdrop_draws=${navBackdropDraws.get()}"
        PlatformLog.d(TAG, message)
    }

    fun onSnapshotRecorded() = increment("bili.video_card.snapshot_records", snapshotRecords)

    fun onBlurEffectUpdated() = increment("bili.video_card.blur_updates", blurEffectUpdates)

    fun onSourceLayerDrawn() = increment("bili.video_card.source_layer_draws", sourceLayerDraws)

    fun onNavBackdropDrawn() = increment("bili.video_card.nav_backdrop_draws", navBackdropDraws)

    fun onExposureChanged(exposure: VideoCardTransitionExposure) {
        setCounter("bili.video_card.exposure", exposure.ordinal.toLong())
    }

    fun onDepthAnimationJobChanged(active: Boolean) {
        setCounter("bili.video_card.depth_jobs", if (active) 1L else 0L)
    }

    fun onNavigationBackJobChanged(active: Boolean) {
        setCounter("bili.video_card.back_jobs", if (active) 1L else 0L)
    }

    private fun increment(name: String, counter: PlatformAtomicLong) {
        val value = counter.incrementAndGet()
        setCounter(name, value)
    }

    private fun setCounter(name: String, value: Long) {
        PlatformPerfTrace.setCounter(name, value)
    }
}
