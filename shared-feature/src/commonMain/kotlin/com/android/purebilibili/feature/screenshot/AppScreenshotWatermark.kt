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
    val subtitle: String? = null,
) {
    val hasVideoInfo: Boolean
        get() = !title.isNullOrBlank() || !bvid.isNullOrBlank()

    fun metaText(): String? = subtitle?.trim()?.takeIf { it.isNotEmpty() }
}

data class AppScreenshotWatermarkHeaderSpec(
    val headerHeightPx: Int,
    val horizontalPaddingPx: Int,
    val iconSizePx: Int,
    val iconTextGapPx: Int,
    val titleTextPx: Float,
    val metaTextPx: Float,
    val lineSpacingPx: Float,
)

fun resolveAppScreenshotWatermarkHeaderSpec(
    imageWidthPx: Int,
    hasMetaSubtitle: Boolean = false,
): AppScreenshotWatermarkHeaderSpec {
    val safeWidth = imageWidthPx.coerceAtLeast(320)
    val headerHeightPx = resolveWatermarkHeaderHeightPx(
        contentWidthPx = imageWidthPx,
        hasVideoMetadata = hasMetaSubtitle,
    )
    val horizontalPaddingPx = (safeWidth * 0.032f).roundToInt().coerceIn(20, 48)
    val iconSizePx = (headerHeightPx * 0.56f).roundToInt().coerceIn(40, 112)
    val iconTextGapPx = (safeWidth * 0.022f).roundToInt().coerceIn(12, 32)
    val titleTextPx = (headerHeightPx * (if (hasMetaSubtitle) 0.24f else 0.30f)).coerceIn(18f, 44f)
    val metaTextPx = (headerHeightPx * 0.18f).coerceIn(14f, 32f)
    val lineSpacingPx = (headerHeightPx * 0.06f).coerceIn(4f, 12f)
    return AppScreenshotWatermarkHeaderSpec(
        headerHeightPx = headerHeightPx,
        horizontalPaddingPx = horizontalPaddingPx,
        iconSizePx = iconSizePx,
        iconTextGapPx = iconTextGapPx,
        titleTextPx = titleTextPx,
        metaTextPx = metaTextPx,
        lineSpacingPx = lineSpacingPx,
    )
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
