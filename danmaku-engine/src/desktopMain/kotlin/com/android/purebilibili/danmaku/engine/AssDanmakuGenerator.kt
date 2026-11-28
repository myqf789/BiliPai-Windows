package com.android.purebilibili.danmaku.engine

import java.util.Locale
import kotlin.math.roundToInt

/** Result of generating a complete ASS subtitle document and its matching spatial index. */
data class AssDanmakuDocument(
    val assContent: String,
    val placements: List<AssDanmakuPlacement>,
    val spatialIndex: DanmakuSpatialIndex,
    val renderedCount: Int,
    val filteredCount: Int,
)

/**
 * Generates valid ASS (SubStation Alpha v4+) documents for `libmpv` / `libass` GPU synthesis
 * while emitting exact [AssDanmakuPlacement] geometry for zero-recomposition mouse hit-testing.
 */
object AssDanmakuGenerator {
    private const val DEFAULT_GAP_PX = 24f
    private const val TOP_MARGIN_PX = 12f
    private const val BOTTOM_MARGIN_PX = 12f
    private const val UP_BADGE_BGR_HEX = "9966FB"

    fun generate(
        items: List<DanmakuItem>,
        config: DanmakuStyleConfig = DanmakuStyleConfig(),
        title: String = "BiliPai Danmaku",
        measureTextWidth: ((text: String, fontSizePx: Float) -> Float)? = null,
    ): AssDanmakuDocument {
        val resW = config.resolutionWidth.coerceAtLeast(320)
        val resH = config.resolutionHeight.coerceAtLeast(180)
        val fontScale = config.fontScale.coerceIn(0.4f, 2.5f)
        val baseFontPx = (config.baseFontSizePx * fontScale).coerceAtLeast(12f)
        val lineHeightPx = (baseFontPx * config.lineHeightMultiplier.coerceIn(1.0f, 2.5f))
            .coerceAtLeast(baseFontPx)

        val areaRatio = config.displayAreaRatio.coerceIn(0.1f, 1.0f)
        val displayAreaHeight = (resH * areaRatio).coerceAtLeast(lineHeightPx + TOP_MARGIN_PX)
        val usableHeight = (displayAreaHeight - TOP_MARGIN_PX).coerceAtLeast(lineHeightPx)
        val baseLanes = (usableHeight / lineHeightPx).toInt().coerceAtLeast(1)
        val maxLanes = if (config.massiveMode) (baseLanes * 2).coerceAtMost(40) else baseLanes

        val speedFactor = (config.playSpeedPercent.coerceIn(25, 400) / 100f)
        val scrollDurationMs = (config.scrollDurationMs.coerceAtLeast(500L) / speedFactor)
            .toLong()
            .coerceAtLeast(400L)
        val pinnedDurationMs = (config.pinnedDurationMs.coerceAtLeast(500L) / speedFactor)
            .toLong()
            .coerceAtLeast(400L)

        val compiledKeywordFilters = compileKeywordRules(config.blockedKeywords)
        val normalizedBlockedHashes = config.blockedUserHashes
            .mapNotNull(::normalizeUserHashRule)
            .toSet()

        val sorted = items.sortedBy { it.showAtTime }
        val scrollLanes = arrayOfNulls<ScrollLaneState>(maxLanes)
        val reverseLanes = arrayOfNulls<ScrollLaneState>(maxLanes)
        val topLaneEndMs = LongArray(maxLanes)
        val bottomLaneEndMs = LongArray(maxLanes)

        val placements = ArrayList<AssDanmakuPlacement>(sorted.size)
        val assAlphaHex = toAssAlphaHex(config.opacity)
        var filteredCount = 0

        val sb = StringBuilder(sorted.size * 112 + 512)
        appendScriptHeader(sb, title, resW, resH, baseFontPx, assAlphaHex, config)

        for (item in sorted) {
            val displayText = item.text?.takeIf { it.isNotBlank() }
                ?: item.mergedOriginalText?.takeIf { it.isNotBlank() }
                ?: continue
            val originalText = item.mergedOriginalText?.takeIf { it.isNotBlank() } ?: displayText

            if (!passesFilters(item, displayText, originalText, config, compiledKeywordFilters, normalizedBlockedHashes)) {
                filteredCount++
                continue
            }

            val isUp = item.isUpOwner || (
                !config.upOwnerUserHash.isNullOrBlank() &&
                    item.userHash.equals(config.upOwnerUserHash.trim(), ignoreCase = true)
                )
            val badgeText = if (isUp && config.upBadgePrefix.isNotEmpty()) config.upBadgePrefix else ""
            val fullMeasureText = if (badgeText.isEmpty()) displayText else "$badgeText$displayText"

            val itemFontPx = (
                item.textSize?.times(fontScale)
                    ?: (baseFontPx * item.textSizeScale.coerceIn(0.48f, 2.56f))
                ).coerceAtLeast(12f)
            val widthPx = (measureTextWidth?.invoke(fullMeasureText, itemFontPx)
                ?: estimateTextWidthPx(fullMeasureText, itemFontPx))
                .coerceAtLeast(itemFontPx * 0.6f)
            val lineCount = fullMeasureText.count { it == '\n' } + 1
            val heightPx = (lineCount * itemFontPx * 1.15f).coerceAtLeast(itemFontPx)

            val startMs = item.showAtTime.coerceAtLeast(0L)
            val rgb24 = (item.textColor ?: 0xFFFFFF) and 0xFFFFFF
            val bgrHex = toAssBgrHex(rgb24)
            val fontSizeTag = if (kotlin.math.abs(itemFontPx - baseFontPx) >= 0.5f) {
                "\\fs${itemFontPx.roundToInt()}"
            } else {
                ""
            }
            val underlineTag = if (item.hasUnderline) "\\u1" else ""
            val strokeTag = if (item.textStrokeWidth == 0f) "\\bord0" else ""

            val placement: AssDanmakuPlacement
            val overrideTag: String

            when (item.layerType) {
                DANMAKU_LAYER_TOP -> {
                    val endMs = startMs + pinnedDurationMs
                    val lane = allocateFixedLane(topLaneEndMs, startMs, endMs)
                    val laneY = TOP_MARGIN_PX + lane * lineHeightPx
                    val xStart = (resW - widthPx) * 0.5f
                    placement = AssDanmakuPlacement(
                        item = item,
                        startMs = startMs,
                        endMs = endMs,
                        laneY = laneY,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        xStart = xStart,
                        xEnd = xStart,
                        isScroll = false,
                        resolutionWidth = resW,
                        resolutionHeight = resH,
                    )
                    overrideTag = buildOverrideTag(
                        positionTag = "\\an8\\pos(${resW / 2},${laneY.roundToInt()})",
                        bgrHex = bgrHex,
                        alphaHex = assAlphaHex,
                        fontSizeTag = fontSizeTag,
                        underlineTag = underlineTag,
                        strokeTag = strokeTag,
                    )
                }

                DANMAKU_LAYER_BOTTOM -> {
                    val endMs = startMs + pinnedDurationMs
                    val lane = allocateFixedLane(bottomLaneEndMs, startMs, endMs)
                    val bottomAnchorY = (resH - BOTTOM_MARGIN_PX - lane * lineHeightPx).coerceAtLeast(heightPx)
                    val laneY = (bottomAnchorY - heightPx).coerceAtLeast(0f)
                    val xStart = (resW - widthPx) * 0.5f
                    placement = AssDanmakuPlacement(
                        item = item,
                        startMs = startMs,
                        endMs = endMs,
                        laneY = laneY,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        xStart = xStart,
                        xEnd = xStart,
                        isScroll = false,
                        resolutionWidth = resW,
                        resolutionHeight = resH,
                    )
                    overrideTag = buildOverrideTag(
                        positionTag = "\\an2\\pos(${resW / 2},${bottomAnchorY.roundToInt()})",
                        bgrHex = bgrHex,
                        alphaHex = assAlphaHex,
                        fontSizeTag = fontSizeTag,
                        underlineTag = underlineTag,
                        strokeTag = strokeTag,
                    )
                }

                DANMAKU_LAYER_REVERSE -> {
                    val endMs = startMs + scrollDurationMs
                    val lane = allocateScrollLane(
                        lanes = reverseLanes,
                        startMs = startMs,
                        endMs = endMs,
                        widthPx = widthPx,
                        viewportWidthPx = resW.toFloat(),
                    )
                    val laneY = TOP_MARGIN_PX + lane * lineHeightPx
                    val xStart = -widthPx
                    val xEnd = resW.toFloat()
                    placement = AssDanmakuPlacement(
                        item = item,
                        startMs = startMs,
                        endMs = endMs,
                        laneY = laneY,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        xStart = xStart,
                        xEnd = xEnd,
                        isScroll = true,
                        resolutionWidth = resW,
                        resolutionHeight = resH,
                    )
                    overrideTag = buildOverrideTag(
                        positionTag = "\\an7\\move(${xStart.roundToInt()},${laneY.roundToInt()},${xEnd.roundToInt()},${laneY.roundToInt()})",
                        bgrHex = bgrHex,
                        alphaHex = assAlphaHex,
                        fontSizeTag = fontSizeTag,
                        underlineTag = underlineTag,
                        strokeTag = strokeTag,
                    )
                }

                else -> {
                    val endMs = startMs + scrollDurationMs
                    val lane = allocateScrollLane(
                        lanes = scrollLanes,
                        startMs = startMs,
                        endMs = endMs,
                        widthPx = widthPx,
                        viewportWidthPx = resW.toFloat(),
                    )
                    val laneY = TOP_MARGIN_PX + lane * lineHeightPx
                    val xStart = resW.toFloat()
                    val xEnd = -widthPx
                    placement = AssDanmakuPlacement(
                        item = item,
                        startMs = startMs,
                        endMs = endMs,
                        laneY = laneY,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        xStart = xStart,
                        xEnd = xEnd,
                        isScroll = true,
                        resolutionWidth = resW,
                        resolutionHeight = resH,
                    )
                    overrideTag = buildOverrideTag(
                        positionTag = "\\an7\\move(${xStart.roundToInt()},${laneY.roundToInt()},${xEnd.roundToInt()},${laneY.roundToInt()})",
                        bgrHex = bgrHex,
                        alphaHex = assAlphaHex,
                        fontSizeTag = fontSizeTag,
                        underlineTag = underlineTag,
                        strokeTag = strokeTag,
                    )
                }
            }

            placements.add(placement)

            val escapedBody = escapeAss(displayText)
            val formattedText = if (badgeText.isNotEmpty()) {
                val escapedBadge = escapeAss(badgeText)
                "{\\c&H$UP_BADGE_BGR_HEX&}$escapedBadge{\\c&H$bgrHex&}$escapedBody"
            } else {
                escapedBody
            }

            sb.append("Dialogue: ")
                .append(if (placement.isScroll) 0 else 1)
                .append(',')
                .append(formatAssTimestamp(placement.startMs))
                .append(',')
                .append(formatAssTimestamp(placement.endMs))
                .append(",Default,,0,0,0,,")
                .append(overrideTag)
                .append(formattedText)
                .append('\n')
        }

        val assContent = sb.toString()
        val spatialIndex = DanmakuSpatialIndex(
            placements = placements,
            resolutionWidth = resW,
            resolutionHeight = resH,
        )
        return AssDanmakuDocument(
            assContent = assContent,
            placements = placements,
            spatialIndex = spatialIndex,
            renderedCount = placements.size,
            filteredCount = filteredCount,
        )
    }

    internal fun estimateTextWidthPx(text: String, fontSizePx: Float): Float {
        if (text.isEmpty()) return 0f
        var maxLineWidth = 0f
        var currentLineWidth = 0f
        for (ch in text) {
            if (ch == '\r') continue
            if (ch == '\n') {
                if (currentLineWidth > maxLineWidth) maxLineWidth = currentLineWidth
                currentLineWidth = 0f
                continue
            }
            val advance = when {
                ch.code >= 0x2E80 -> fontSizePx * 1.0f
                ch in "ilI1.,!|:'` " -> fontSizePx * 0.35f
                ch in 'A'..'Z' || ch in '0'..'9' || ch in "@#%WM" -> fontSizePx * 0.62f
                else -> fontSizePx * 0.56f
            }
            currentLineWidth += advance
        }
        if (currentLineWidth > maxLineWidth) maxLineWidth = currentLineWidth
        return maxLineWidth
    }

    private fun appendScriptHeader(
        sb: StringBuilder,
        title: String,
        resW: Int,
        resH: Int,
        baseFontPx: Float,
        assAlphaHex: String,
        config: DanmakuStyleConfig,
    ) {
        val safeTitle = title.replace('\r', ' ').replace('\n', ' ').ifBlank { "BiliPai Danmaku" }
        val safeFont = config.fontName.replace(',', ' ').ifBlank { "Sans" }
        val boldFlag = if (config.bold) -1 else 0
        val outlineWidth = config.strokeWidth.coerceIn(0f, 8f)
        val strokeBgrHex = toAssBgrHex(config.strokeColor and 0xFFFFFF)

        sb.append("[Script Info]\n")
        sb.append("Title: ").append(safeTitle).append('\n')
        sb.append("ScriptType: v4.00+\n")
        sb.append("PlayResX: ").append(resW).append('\n')
        sb.append("PlayResY: ").append(resH).append('\n')
        sb.append("WrapStyle: 2\n")
        sb.append("ScaledBorderAndShadow: yes\n\n")

        sb.append("[V4+ Styles]\n")
        sb.append("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n")
        sb.append("Style: Default,")
            .append(safeFont).append(',')
            .append(baseFontPx.roundToInt()).append(',')
            .append("&H").append(assAlphaHex).append("FFFFFF,")
            .append("&H").append(assAlphaHex).append("FFFFFF,")
            .append("&H").append(assAlphaHex).append(strokeBgrHex).append(',')
            .append("&H80000000,")
            .append(boldFlag).append(",0,0,0,100,100,0,0,1,")
            .append(String.format(Locale.US, "%.2f", outlineWidth)).append(",0,7,0,0,0,1\n\n")

        sb.append("[Events]\n")
        sb.append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
    }

    private fun buildOverrideTag(
        positionTag: String,
        bgrHex: String,
        alphaHex: String,
        fontSizeTag: String,
        underlineTag: String,
        strokeTag: String,
    ): String = "{$positionTag\\c&H$bgrHex&\\alpha&H$alphaHex&$fontSizeTag$underlineTag$strokeTag}"

    private fun passesFilters(
        item: DanmakuItem,
        displayText: String,
        originalText: String,
        config: DanmakuStyleConfig,
        keywordMatchers: List<KeywordRuleMatcher>,
        blockedUserHashes: Set<String>,
    ): Boolean {
        if (item.danmakuId != 0L && item.danmakuId in config.hiddenIds) return false
        if (originalText in config.hiddenTexts || displayText in config.hiddenTexts) return false

        val blockTypes = config.blockTypes
        val typeAllowed = when (item.layerType) {
            DANMAKU_LAYER_TOP -> blockTypes.allowTop
            DANMAKU_LAYER_BOTTOM -> blockTypes.allowBottom
            DANMAKU_LAYER_REVERSE -> blockTypes.allowReverse
            else -> blockTypes.allowScroll
        }
        if (!typeAllowed) return false

        if (!blockTypes.allowColorful) {
            val rgb = (item.textColor ?: 0xFFFFFF) and 0xFFFFFF
            if (item.isVipGradualColor || rgb != 0xFFFFFF) return false
        }

        if (blockedUserHashes.isNotEmpty() && item.userHash.isNotBlank()) {
            val normalizedItemHash = normalizeUserHashRule(item.userHash)
            if (normalizedItemHash != null && normalizedItemHash in blockedUserHashes) return false
        }

        if (keywordMatchers.isNotEmpty()) {
            for (matcher in keywordMatchers) {
                if (matcher.matches(originalText) || matcher.matches(displayText)) {
                    return false
                }
            }
        }
        return true
    }

    private class ScrollLaneState(
        val startMs: Long,
        val endMs: Long,
        val widthPx: Float,
        val speedPxPerMs: Float,
    )

    private fun allocateScrollLane(
        lanes: Array<ScrollLaneState?>,
        startMs: Long,
        endMs: Long,
        widthPx: Float,
        viewportWidthPx: Float,
    ): Int {
        val durationMs = (endMs - startMs).coerceAtLeast(1L).toFloat()
        val incomingSpeed = ((viewportWidthPx + widthPx) / durationMs).coerceAtLeast(0.001f)

        var bestFallbackLane = 0
        var earliestAllowedStart = Long.MAX_VALUE

        for (i in lanes.indices) {
            val previous = lanes[i]
            if (previous == null) {
                lanes[i] = ScrollLaneState(startMs, endMs, widthPx, incomingSpeed)
                return i
            }
            val tailClearMs = previous.startMs +
                ((previous.widthPx + DEFAULT_GAP_PX) / previous.speedPxPerMs).toLong()
            val catchUpClearMs = previous.endMs -
                ((viewportWidthPx - DEFAULT_GAP_PX) / incomingSpeed).toLong()
            val requiredStartMs = maxOf(tailClearMs, catchUpClearMs)

            if (startMs >= requiredStartMs) {
                lanes[i] = ScrollLaneState(startMs, endMs, widthPx, incomingSpeed)
                return i
            }
            if (requiredStartMs < earliestAllowedStart) {
                earliestAllowedStart = requiredStartMs
                bestFallbackLane = i
            }
        }

        lanes[bestFallbackLane] = ScrollLaneState(startMs, endMs, widthPx, incomingSpeed)
        return bestFallbackLane
    }

    private fun allocateFixedLane(endTimes: LongArray, startMs: Long, endMs: Long): Int {
        for (i in endTimes.indices) {
            if (endTimes[i] <= startMs) {
                endTimes[i] = endMs
                return i
            }
        }
        var earliestIndex = 0
        for (i in 1 until endTimes.size) {
            if (endTimes[i] < endTimes[earliestIndex]) earliestIndex = i
        }
        endTimes[earliestIndex] = endMs
        return earliestIndex
    }

    private sealed interface KeywordRuleMatcher {
        fun matches(text: String): Boolean
    }

    private class SubstringMatcher(private val keyword: String) : KeywordRuleMatcher {
        override fun matches(text: String): Boolean = text.contains(keyword, ignoreCase = true)
    }

    private class RegexMatcher(private val regex: Regex) : KeywordRuleMatcher {
        override fun matches(text: String): Boolean = regex.containsMatchIn(text)
    }

    private fun compileKeywordRules(rules: List<String>): List<KeywordRuleMatcher> {
        if (rules.isEmpty()) return emptyList()
        return rules.mapNotNull { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val regexBody = when {
                trimmed.startsWith("regex:", ignoreCase = true) -> trimmed.substring(6).trim()
                trimmed.startsWith("re:", ignoreCase = true) -> trimmed.substring(3).trim()
                trimmed.startsWith("r=", ignoreCase = true) -> trimmed.substring(2).trim()
                trimmed.length >= 2 && trimmed.startsWith("/") && trimmed.endsWith("/") ->
                    trimmed.substring(1, trimmed.length - 1).trim()
                else -> null
            }
            if (regexBody != null) {
                if (regexBody.isEmpty()) return@mapNotNull null
                runCatching { RegexMatcher(Regex(regexBody, RegexOption.IGNORE_CASE)) }.getOrNull()
            } else {
                SubstringMatcher(trimmed)
            }
        }
    }

    private fun normalizeUserHashRule(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val stripped = when {
            trimmed.startsWith("uid:", ignoreCase = true) -> trimmed.substring(4)
            trimmed.startsWith("hash:", ignoreCase = true) -> trimmed.substring(5)
            trimmed.startsWith("user:", ignoreCase = true) -> trimmed.substring(5)
            trimmed.startsWith("u=", ignoreCase = true) -> trimmed.substring(2)
            trimmed.startsWith("@") -> trimmed.substring(1)
            else -> trimmed
        }.trim()
        return stripped.lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }
    }

    private fun toAssAlphaHex(opacity: Float): String {
        val clamped = opacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        val assAlpha = ((1f - clamped) * 255f).roundToInt().coerceIn(0, 255)
        return String.format(Locale.US, "%02X", assAlpha)
    }

    private fun toAssBgrHex(rgb24: Int): String {
        val r = (rgb24 shr 16) and 0xFF
        val g = (rgb24 shr 8) and 0xFF
        val b = rgb24 and 0xFF
        return String.format(Locale.US, "%02X%02X%02X", b, g, r)
    }

    private fun formatAssTimestamp(ms: Long): String {
        val totalCentis = ms.coerceAtLeast(0L) / 10L
        val centis = totalCentis % 100
        val totalSec = totalCentis / 100
        val sec = totalSec % 60
        val totalMin = totalSec / 60
        val min = totalMin % 60
        val hour = totalMin / 60
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hour, min, sec, centis)
    }

    private fun escapeAss(text: String): String = text
        .replace("\\", "\\\\")
        .replace("{", "\\{")
        .replace("}", "\\}")
        .replace("\r\n", "\\N")
        .replace("\n", "\\N")
        .replace("\r", "\\N")
}
