package com.android.purebilibili.feature.video.playback.policy

internal const val MIN_AB_LOOP_SPAN_MS = 500L

data class VideoAbLoopState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null,
) {
    val isActive: Boolean
        get() = pointAMs != null && pointBMs != null && pointBMs - pointAMs >= MIN_AB_LOOP_SPAN_MS

    val hasAnyPoint: Boolean
        get() = pointAMs != null || pointBMs != null

    fun shouldLoopBack(currentPositionMs: Long): Boolean {
        val end = pointBMs ?: return false
        return isActive && currentPositionMs >= end
    }
}

fun resolveAbLoopProgressFractions(
    pointAMs: Long?,
    pointBMs: Long?,
    durationMs: Long,
): Pair<Float?, Float?> {
    if (durationMs <= 0L) return null to null
    val startFraction = pointAMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
    val endFraction = pointBMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
    return startFraction to endFraction
}
