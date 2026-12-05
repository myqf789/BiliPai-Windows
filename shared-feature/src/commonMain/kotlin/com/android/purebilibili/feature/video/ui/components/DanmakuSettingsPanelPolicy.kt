package com.android.purebilibili.feature.video.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.store.DanmakuPanelWidthMode
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.feature.video.danmaku.DanmakuBlockRuleSections
import com.android.purebilibili.feature.video.danmaku.DanmakuSliderPreviewTarget
import com.android.purebilibili.feature.video.danmaku.mergeDanmakuBlockRuleSections
import com.android.purebilibili.feature.video.danmaku.parseDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.partitionDanmakuBlockRules
import kotlin.math.roundToInt

enum class DanmakuSettingsPanelAnchor {
    Center,
    End,
    Bottom
}

data class DanmakuSettingsPanelSurfaceColors(
    val panelColor: Color,
    val itemColor: Color,
    val titleColor: Color,
    val supportingColor: Color,
    val dividerColor: Color,
    val badgeBackgroundColor: Color,
    val badgeBorderColor: Color,
    val badgeContentColor: Color,
    val sliderActiveTrackColor: Color,
    val sliderInactiveTrackColor: Color,
    val sliderActiveTickColor: Color,
    val sliderInactiveTickColor: Color,
    val sliderThumbColor: Color,
    val resetButtonColor: Color,
    val resetButtonBackgroundColor: Color,
    val fieldBorderColor: Color,
    val fieldBackgroundColor: Color
)

internal fun resolveDanmakuSettingsPanelSurfaceColors(
    colorScheme: ColorScheme
): DanmakuSettingsPanelSurfaceColors {
    val isDark = colorScheme.surface.luminance() < 0.5f
    val titleColor = colorScheme.onSurface
    val supportingColor = colorScheme.onSurfaceVariant.copy(
        alpha = if (isDark) 0.78f else 0.72f
    )
    val panelColor = colorScheme.surface
    val itemColor = if (isDark) {
        colorScheme.surfaceContainer
    } else {
        colorScheme.surfaceContainerLowest
    }
    val badgeColors = resolveAccessibleContainerColors(
        containerColor = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.85f),
        contentColor = if (isDark) colorScheme.primary else colorScheme.onPrimaryContainer,
        backgroundColor = itemColor,
        fallbackContentColors = listOf(colorScheme.onSurface, colorScheme.onBackground),
    )

    // 深色：高对比容器；浅色：纯 surface + 低阴影，避免发灰糊成一团
    return DanmakuSettingsPanelSurfaceColors(
        panelColor = panelColor,
        itemColor = itemColor,
        titleColor = titleColor,
        supportingColor = supportingColor,
        dividerColor = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
        badgeBackgroundColor = badgeColors.containerColor,
        badgeBorderColor = colorScheme.primary.copy(alpha = if (isDark) 0.45f else 0.28f),
        badgeContentColor = badgeColors.contentColor,
        sliderActiveTrackColor = colorScheme.primary,
        sliderInactiveTrackColor = colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.85f else 1f),
        sliderActiveTickColor = colorScheme.primary.copy(alpha = 0.4f),
        sliderInactiveTickColor = colorScheme.onSurface.copy(alpha = if (isDark) 0.18f else 0.12f),
        sliderThumbColor = colorScheme.primary,
        resetButtonColor = colorScheme.onSurfaceVariant,
        resetButtonBackgroundColor = colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
        fieldBorderColor = colorScheme.outline.copy(alpha = if (isDark) 0.45f else 0.35f),
        fieldBackgroundColor = if (isDark) {
            colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
        } else {
            colorScheme.surfaceContainerLow
        }
    )
}

internal fun resolveDanmakuBlockManagerSections(blockRulesRaw: String): DanmakuBlockRuleSections {
    return partitionDanmakuBlockRules(parseDanmakuBlockRules(blockRulesRaw))
}

internal fun persistDanmakuBlockManagerSections(sections: DanmakuBlockRuleSections): String {
    return mergeDanmakuBlockRuleSections(
        keywordRules = sections.keywordRules,
        regexRules = sections.regexRules,
        userHashRules = sections.userHashRules
    ).joinToString(separator = "\n")
}

internal fun resolveDanmakuBlockRuleCount(sections: DanmakuBlockRuleSections): Int {
    return sections.keywordRules.size + sections.regexRules.size + sections.userHashRules.size
}

internal fun resolveDanmakuBlockRuleBadgeText(count: Int): String {
    if (count <= 0) return "0"
    return if (count > 99) "99+" else count.toString()
}

internal fun resolveDanmakuBlockManagerTabLabel(label: String, count: Int): String {
    return if (count > 0) "$label $count" else label
}

enum class DanmakuSettingsPanelPresentation {
    CenteredDialog,
    BottomSheet
}

data class DanmakuSettingsPanelLayoutPolicy(
    val presentation: DanmakuSettingsPanelPresentation,
    val anchor: DanmakuSettingsPanelAnchor,
    val horizontalPaddingDp: Int,
    val bottomPaddingDp: Int,
    val minWidthDp: Int,
    val maxWidthDp: Int,
    val maxHeightDp: Int
)

fun resolveDanmakuSettingsPanelLayoutPolicy(
    isFullscreen: Boolean,
    screenWidthDp: Int,
    screenHeightDp: Int,
    fullscreenWidthMode: DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD
): DanmakuSettingsPanelLayoutPolicy {
    val landscape = screenWidthDp > screenHeightDp
    val width = if (landscape) minOf(380, screenWidthDp / 2) else minOf(400, screenWidthDp)
    return DanmakuSettingsPanelLayoutPolicy(
        presentation = if (landscape) DanmakuSettingsPanelPresentation.CenteredDialog else DanmakuSettingsPanelPresentation.BottomSheet,
        anchor = if (landscape) DanmakuSettingsPanelAnchor.End else DanmakuSettingsPanelAnchor.Bottom,
        horizontalPaddingDp = 12,
        bottomPaddingDp = 12,
        minWidthDp = 0,
        maxWidthDp = width.coerceAtLeast(1),
        maxHeightDp = (if (landscape) screenHeightDp - 24 else (screenHeightDp * 0.7f).roundToInt()).coerceAtLeast(1),
    )
}

internal fun shouldDismissDanmakuSettingsPanelFromBackdropGesture(
    maxDragDistancePx: Float,
    touchSlopPx: Float
): Boolean {
    return maxDragDistancePx <= touchSlopPx
}

/**
 * Danmaku Settings Panel
 *
 * A modern, visually appealing panel for configuring danmaku settings:
 * - Opacity
 * - Font scale
 * - Speed
 * - Display area
 *
 * Requirement Reference: AC2.4 - Reusable DanmakuSettingsPanel
 */
enum class DanmakuSliderParameter {
    OPACITY, FONT_SCALE, FONT_WEIGHT, SPEED, DISPLAY_AREA, STROKE_WIDTH, LINE_HEIGHT,
    SCROLL_DURATION, STATIC_DURATION,
}

fun applyDanmakuSliderPreview(
    manager: DanmakuSliderPreviewTarget,
    parameter: DanmakuSliderParameter,
    value: Float,
) {
    when (parameter) {
        DanmakuSliderParameter.OPACITY -> manager.opacity = value
        DanmakuSliderParameter.FONT_SCALE -> manager.fontScale = value
        DanmakuSliderParameter.FONT_WEIGHT -> manager.fontWeight = value.roundToInt()
        DanmakuSliderParameter.SPEED -> manager.speedFactor = value
        DanmakuSliderParameter.DISPLAY_AREA -> manager.displayArea = value
        DanmakuSliderParameter.STROKE_WIDTH -> manager.strokeWidth = value
        DanmakuSliderParameter.LINE_HEIGHT -> manager.lineHeight = value
        DanmakuSliderParameter.SCROLL_DURATION -> manager.scrollDurationSeconds = value
        DanmakuSliderParameter.STATIC_DURATION -> manager.staticDurationSeconds = value
    }
}
