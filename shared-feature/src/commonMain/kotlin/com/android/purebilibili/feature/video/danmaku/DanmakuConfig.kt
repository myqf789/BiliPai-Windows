package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuRenderConfig

/**
 * 弹幕配置管理
 *
 * 管理弹幕的样式、速度、透明度等设置，适配跨端 [DanmakuRenderConfig]。
 */
class DanmakuConfig {
    var isEnabled = true
    var opacity = 0.85f
    var fontScale = 1.0f
    var fontWeight = 5
    var speedFactor = 1.0f
    var scrollDurationSeconds = 7.0f
    var displayAreaRatio = 0.5f
    var lineHeight = 1.6f
    var strokeEnabled = true
    var strokeWidth = 1.5f
    var staticDurationSeconds = 4.0f
    var scrollFixedVelocity = false
    var staticDanmakuToScroll = false
    var massiveMode = false
    var mergeDuplicates = true
    var duplicateMergeWindowMs = 15_000
    var duplicateMergeCountThreshold = 2
    var duplicateSuppressThreshold = 0
    var allowScroll = true
    var allowTop = true
    var allowBottom = true
    var allowColorful = true
    var allowSpecial = true
    var weightFilterLevel = 0
    var blockedRules: List<String> = emptyList()
    var smartOcclusionEnabled = false
    var topMarginPx = 0
    var hotBarReservedHeightPx = 0f

    /** Resolve app settings into the renderer-neutral configuration contract. */
    fun resolveRenderConfig(viewport: DanmakuViewport, isFullscreen: Boolean): DanmakuRenderConfig {
        val viewWidth = viewport.widthPx
        val viewHeight = viewport.heightPx
        val resolvedTextSize = resolveDanmakuTextSizePx(viewport.density, fontScale, isFullscreen)
        val resolvedStrokeWidth = if (strokeEnabled) {
            resolveDanmakuStrokeWidthPx(viewport.density, strokeWidth)
        } else {
            0f
        }
        val layerLineHeightPx = resolveDanmakuLayerLineHeightPx(
            fontSize = resolvedTextSize,
            lineHeightMultiplier = lineHeight,
        )
        val scrollDuration = resolveDanmakuScrollDurationMillis(
            scrollDurationSeconds = scrollDurationSeconds,
            speedFactor = speedFactor,
            scrollFixedVelocity = scrollFixedVelocity,
            viewportWidthPx = viewWidth,
        )
        val areaRatio = resolveEffectiveDanmakuDisplayAreaRatio(
            displayAreaRatio = displayAreaRatio,
            fillDisplayArea = viewport.fillDisplayArea,
        )
        val hotBarSpace = resolveDanmakuHotBarReservedHeightPx(hotBarReservedHeightPx, viewHeight)
        val topMargin = hotBarSpace
        val visibleHeightPx = if (viewHeight > 0) {
            (viewHeight * areaRatio - topMargin).coerceAtLeast(0f)
        } else {
            0f
        }
        val maxLines = if (viewHeight > 0 && hotBarSpace > 0f && visibleHeightPx <= 0f) {
            0
        } else {
            resolveDanmakuVisibleLineCount(
                visibleHeightPx = visibleHeightPx,
                areaRatioHint = areaRatio,
                fontSize = resolvedTextSize,
                strokeWidth = resolvedStrokeWidth,
                strokeEnabled = strokeEnabled,
                lineHeight = lineHeight,
                massiveMode = massiveMode,
            )
        }
        val bottomInset = if (viewHeight > 0) viewHeight * (1f - areaRatio) else 0f
        val pinnedDuration = resolveDanmakuPinnedDurationMillis(staticDurationSeconds)
        topMarginPx = topMargin.toInt()

        return DanmakuRenderConfig(
            alpha = (opacity * 255).toInt(),
            textSizePx = resolvedTextSize,
            typeface = resolveDanmakuTypeface(fontWeight),
            strokeWidthPx = resolvedStrokeWidth,
            strokeColor = 0xFF000000.toInt(),
            scrollDurationMs = scrollDuration,
            lineHeightPx = layerLineHeightPx,
            lineMarginPx = 0f,
            lineCount = maxLines,
            topMarginPx = topMargin,
            bottomMarginPx = bottomInset,
            pinnedDurationMs = pinnedDuration,
        )
    }

    companion object {
        fun getStatusBarHeight(context: PlatformContext): Int = resolveStatusBarHeightPx(context)
    }
}

fun resolveEffectiveDanmakuDisplayAreaRatio(
    displayAreaRatio: Float,
    fillDisplayArea: Boolean,
): Float = if (fillDisplayArea) 1f else displayAreaRatio.coerceIn(0.1f, 1f)

private const val DANMAKU_BASE_TEXT_SIZE_DP = 15f
private const val DANMAKU_FULLSCREEN_TEXT_SIZE_DP = 18f

fun resolveDanmakuTextSizePx(
    density: Float,
    fontScale: Float,
    isFullscreen: Boolean,
): Float {
    val baseSizeDp = if (isFullscreen) DANMAKU_FULLSCREEN_TEXT_SIZE_DP else DANMAKU_BASE_TEXT_SIZE_DP
    return baseSizeDp * density * fontScale.coerceIn(0.5f, 2.5f)
}

fun resolveDanmakuStrokeWidthPx(density: Float, strokeWidth: Float): Float =
    strokeWidth.coerceAtLeast(0f) * density

fun resolveDanmakuScrollDurationMillis(
    scrollDurationSeconds: Float,
    speedFactor: Float,
    scrollFixedVelocity: Boolean,
    viewportWidthPx: Int,
): Long {
    val baseDurationMillis = (scrollDurationSeconds.coerceIn(1f, 50f) * 1000f).toLong()
    val scaledBySpeed = baseDurationMillis * speedFactor.coerceIn(0.5f, 2.0f)
    val viewportFactor = if (scrollFixedVelocity && viewportWidthPx > 0) {
        (viewportWidthPx / 1080f).coerceIn(0.75f, 2.5f)
    } else {
        1.0f
    }
    return (scaledBySpeed * viewportFactor).toLong().coerceAtLeast(1L)
}

fun resolveDanmakuLayerLineHeightPx(
    fontSize: Float,
    lineHeightMultiplier: Float,
): Float = fontSize * lineHeightMultiplier.coerceIn(1f, 3f)

fun resolveDanmakuPinnedDurationMillis(staticDurationSeconds: Float): Long =
    (staticDurationSeconds.coerceIn(1f, 50f) * 1000f).toLong()

fun resolveDanmakuVisibleLineCount(
    visibleHeightPx: Float,
    areaRatioHint: Float,
    fontSize: Float,
    strokeWidth: Float,
    strokeEnabled: Boolean,
    lineHeight: Float,
    massiveMode: Boolean,
): Int {
    if (visibleHeightPx <= 0f) {
        return resolveDanmakuFallbackMaxLines(areaRatioHint)
    }

    val lineHeightMultiplier = lineHeight.coerceIn(1f, 3f)
    val estimatedLineHeight =
        (fontSize + (if (strokeEnabled) strokeWidth else 0f) + 12f) * lineHeightMultiplier
    val estimatedLines = if (estimatedLineHeight > 0f) {
        (visibleHeightPx / estimatedLineHeight).toInt()
    } else {
        0
    }
    val minimumLines = resolveDanmakuMinimumVisibleLines(areaRatioHint)
    val resolvedLines = estimatedLines.coerceAtLeast(minimumLines)
    val requestedLines = if (massiveMode) {
        (resolvedLines.toLong() * 2L).coerceAtMost(40L).toInt()
    } else {
        resolvedLines
    }

    val engineLineHeight = resolveDanmakuLayerLineHeightPx(
        fontSize = fontSize,
        lineHeightMultiplier = lineHeightMultiplier,
    )
    val maxLinesByBudget = if (visibleHeightPx >= engineLineHeight && engineLineHeight > 0f) {
        ((visibleHeightPx - engineLineHeight) / engineLineHeight).toInt() + 1
    } else {
        0
    }
    val budgetedLines = requestedLines.coerceAtMost(maxLinesByBudget)

    return budgetedLines.also {
        PlatformLog.i(
            "DanmakuConfig",
            "DisplayArea: visibleHeight=$visibleHeightPx, estimatedLineHeight=$estimatedLineHeight, " +
                "lineHeight=$engineLineHeight, " +
                "ratio=$areaRatioHint -> estimated=$estimatedLines, max=$maxLinesByBudget, visible=$it",
        )
    }
}

fun resolveDanmakuHotBarReservedHeightPx(
    requestedHeightPx: Float,
    viewportHeightPx: Int,
): Float = if (!requestedHeightPx.isFinite()) {
    0f
} else {
    requestedHeightPx.coerceIn(0f, viewportHeightPx.coerceAtLeast(0).toFloat())
}

fun resolveHotDanmakuSlotHeightPx(
    enabled: Boolean,
    viewport: DanmakuViewport,
    fontScale: Float,
    lineHeightMultiplier: Float,
    isFullscreen: Boolean,
    barMinHeightPx: Float,
): Float {
    if (!enabled || viewport.heightPx <= 0) return 0f
    val lineHeightPx = resolveDanmakuLayerLineHeightPx(
        fontSize = resolveDanmakuTextSizePx(viewport.density, fontScale, isFullscreen),
        lineHeightMultiplier = lineHeightMultiplier,
    )
    val barHeightPx = barMinHeightPx.takeIf { it.isFinite() && it > 0f } ?: 0f
    val lineHeight = lineHeightPx.takeIf { it.isFinite() && it > 0f } ?: 0f
    return resolveDanmakuHotBarReservedHeightPx(
        requestedHeightPx = maxOf(lineHeight, barHeightPx),
        viewportHeightPx = viewport.heightPx,
    )
}

fun resolveDanmakuMinimumVisibleLines(displayAreaRatio: Float): Int = when {
    displayAreaRatio <= 0.25f -> 2
    displayAreaRatio <= 0.5f -> 3
    displayAreaRatio <= 0.75f -> 5
    else -> 6
}

fun resolveDanmakuFallbackMaxLines(displayAreaRatio: Float): Int = when {
    displayAreaRatio <= 0.25f -> 4
    displayAreaRatio <= 0.5f -> 8
    displayAreaRatio <= 0.75f -> 12
    else -> 16
}
