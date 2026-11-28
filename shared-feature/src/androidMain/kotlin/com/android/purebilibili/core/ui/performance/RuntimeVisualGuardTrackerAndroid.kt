package com.android.purebilibili.core.ui.performance

import androidx.metrics.performance.FrameData
import com.android.purebilibili.core.ui.adaptive.isRuntimeVisualGuardTrackedStateKey

fun RuntimeVisualGuardTracker.onFrame(
    session: Any,
    frameData: FrameData,
    nowMs: Long = android.os.SystemClock.uptimeMillis(),
) {
    if (!isActiveSession(session)) return
    onFrame(frameData = frameData, nowMs = nowMs)
}

fun RuntimeVisualGuardTracker.onFrame(
    frameData: FrameData,
    nowMs: Long = android.os.SystemClock.uptimeMillis(),
) {
    val tracked = frameData.states
        .asSequence()
        .filter { isRuntimeVisualGuardTrackedStateKey(it.key) }
        .associate { it.key to it.value }
    onFrameStates(tracked = tracked, isJank = frameData.isJank, nowMs = nowMs)
}
