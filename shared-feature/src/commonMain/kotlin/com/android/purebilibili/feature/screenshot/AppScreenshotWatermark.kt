package com.android.purebilibili.feature.screenshot

import kotlin.math.roundToInt

internal const val GLOBAL_SCREENSHOT_PROMPT_COOLDOWN_MS = 1_800L

fun shouldTriggerGlobalScreenshotPrompt(
    enabled: Boolean,
    blocked: Boolean,
    nowMs: Long,
    lastTriggerMs: Long,
    cooldownMs: Long = GLOBAL_SCREENSHOT_PROMPT_COOLDOWN_MS,
): Boolean {
    if (!enabled || blocked) return false
    if (lastTriggerMs > 0L && nowMs - lastTriggerMs < cooldownMs) return false
    return true
}

data class AppScreenshotWatermarkContext(
    val title: String? = null,
    val bvid: String? = null,
) {
    val hasVideoInfo: Boolean
        get() = !title.isNullOrBlank() || !bvid.isNullOrBlank()
}

fun buildWatermarkVideoMetadataLine(
    title: String?,
    bvid: String?,
): String? {
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
    val cleanBvid = bvid?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        cleanTitle != null && cleanBvid != null -> "$cleanTitle · $cleanBvid"
        cleanTitle != null -> cleanTitle
        cleanBvid != null -> cleanBvid
        else -> null
    }
}

fun resolveWatermarkHeaderHeightPx(
    contentWidthPx: Int,
    hasVideoMetadata: Boolean = false,
): Int {
    if (contentWidthPx <= 0) return if (hasVideoMetadata) 140 else 96
    return if (hasVideoMetadata) {
        (contentWidthPx * 0.132f).roundToInt().coerceIn(132, 232)
    } else {
        (contentWidthPx * 0.088f).roundToInt().coerceIn(88, 164)
    }
}
