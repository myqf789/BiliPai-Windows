package com.android.purebilibili.feature.live

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.ui.CompactCapsuleChromeSpec

const val LIVE_ROOM_COVER_ASPECT_RATIO = 16f / 10f

data class LiveBiliPaiHomeMetrics(
    val safeSpaceDp: Int,
    val cardSpaceDp: Int,
    val cardRadiusDp: Int,
    val coverAspectRatio: Float,
    val followAvatarSizeDp: Int,
    val followItemExtentDp: Int
)

data class LiveVisualSpec(
    val homeMetrics: LiveBiliPaiHomeMetrics,
    val roomCardDetailsMinHeightDp: Int,
    val playerButtonTouchTargetDp: Int,
    val playerButtonVisualSizeDp: Int,
    val playerQualityDialogWidthDp: Int,
    val emptyStateContainerSizeDp: Int,
    val emptyStateIconSizeDp: Int,
)

data class LiveChatInputVisualSpec(
    val controlSizeDp: Int,
    val inputFieldHeightDp: Int,
    val iconSizeDp: Int,
    val sendButtonSizeDp: Int,
    val sendIconOffsetXDp: Int,
    val sendIconOffsetYDp: Int,
    val overlayMessageSpaceDp: Int,
    val likeBadgeOffsetXDp: Int,
    val likeBadgeOffsetYDp: Int,
)

data class LiveSheetVisualSpec(
    val emoticonListMaxHeightDp: Int,
    val emoticonImageHeightDp: Int,
    val contributionListMaxHeightDp: Int,
)

data class LivePlayerControlVisualSpec(
    val rowHeightDp: Int,
    val iconSizeDp: Int,
)

data class LiveBiliPaiChipColors(
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val unselectedContainerColor: Color,
    val unselectedContentColor: Color
)

data class LiveBiliPaiChatBubbleTokens(
    val cornerRadiusDp: Int,
    val horizontalPaddingDp: Int,
    val verticalPaddingDp: Int,
    val fontSizeSp: Int,
    val backgroundAlpha: Float,
    val nameAlpha: Float
)

data class LiveBiliPaiRoomColorTokens(
    val baseBackgroundColor: Color,
    val backdropImageAlpha: Float,
    val inputContainerAlpha: Float,
    val inputOverlayColor: Color,
    val inputContentColor: Color
)

data class LiveInteractionSegmentedControlSpec(
    val horizontalPaddingDp: Int,
    val verticalPaddingDp: Int,
    val heightDp: Int,
    val indicatorHeightDp: Int,
    val labelFontSizeSp: Int
)

data class LandscapeLiveChatVisualSpec(
    val headerFontSizeSp: Int,
    val subtitleFontSizeSp: Int,
    val medalFontSizeSp: Int,
    val messageFontSizeSp: Int,
    val horizontalPaddingDp: Int,
    val verticalPaddingDp: Int,
    val medalHorizontalPaddingDp: Int,
    val medalVerticalPaddingDp: Float,
)

data class LiveMedalBadgeVisualSpec(
    val verticalPaddingDp: Float = 0.5f,
    val dividerWidthDp: Float = 0.5f,
    val heightDp: Int = 16,
    val cornerRadiusDp: Int = 4,
    val horizontalPaddingDp: Int = 4,
    val fontSizeSp: Int = 10,
)


fun resolveLiveVisualSpec(
    tabPresentation: AppTopTabPresentation,
): LiveVisualSpec {
    // 列表在所有材质中共用内容几何，材质差异由 App 组件负责；外边距与首页其他 Tab 统一为 PageHorizontal (16dp)。
    val safeSpaceDp = com.android.purebilibili.core.ui.AppSpacingTokens.PageHorizontal.value.toInt()
    val cardSpaceDp = 8
    val playerButtonVisualSizeDp = 30
    val roomCardDetailsMinHeightDp = 90
    return LiveVisualSpec(
        homeMetrics = LiveBiliPaiHomeMetrics(
            safeSpaceDp = safeSpaceDp,
            cardSpaceDp = cardSpaceDp,
            cardRadiusDp = 12,
            coverAspectRatio = LIVE_ROOM_COVER_ASPECT_RATIO,
            followAvatarSizeDp = 45,
            followItemExtentDp = 70,
        ),
        roomCardDetailsMinHeightDp = roomCardDetailsMinHeightDp,
        playerButtonTouchTargetDp = 30,
        playerButtonVisualSizeDp = playerButtonVisualSizeDp,
        playerQualityDialogWidthDp = 280,
        emptyStateContainerSizeDp = 64,
        emptyStateIconSizeDp = 28,
    )
}

fun resolveLiveChatInputVisualSpec(): LiveChatInputVisualSpec = LiveChatInputVisualSpec(
    controlSizeDp = 30,
    inputFieldHeightDp = 30,
    iconSizeDp = 20,
    sendButtonSizeDp = 30,
    sendIconOffsetXDp = -2,
    sendIconOffsetYDp = 2,
    overlayMessageSpaceDp = 10,
    likeBadgeOffsetXDp = 8,
    likeBadgeOffsetYDp = -6,
)

fun resolveLiveSheetVisualSpec(): LiveSheetVisualSpec = LiveSheetVisualSpec(
    emoticonListMaxHeightDp = 420,
    emoticonImageHeightDp = 34,
    contributionListMaxHeightDp = 360,
)

fun resolveLivePlayerControlVisualSpec(): LivePlayerControlVisualSpec =
    LivePlayerControlVisualSpec(
        rowHeightDp = 40,
        iconSizeDp = 14,
    )

fun resolveLiveBiliPaiHomeMetrics(): LiveBiliPaiHomeMetrics {
    return resolveLiveVisualSpec(
        tabPresentation = AppTopTabPresentation.MOVING_CAPSULE,
    ).homeMetrics
}

fun resolveLiveBiliPaiHomeMetrics(
    tabPresentation: AppTopTabPresentation,
): LiveBiliPaiHomeMetrics {
    return resolveLiveVisualSpec(tabPresentation).homeMetrics
}

fun resolveLiveBiliPaiGridColumns(
    widthDp: Int,
    isTabletLayout: Boolean,
): Int {
    // Same density rule for phones, tablets and resizable windows.
    val contentWidth = (widthDp - 24).coerceAtLeast(1)
    return kotlin.math.ceil((contentWidth - 8).coerceAtLeast(1) / 248.0).toInt().coerceAtLeast(1)
}

fun resolveLiveBiliPaiChipColors(
    selectedContainer: Color,
    selectedContent: Color,
    unselectedContent: Color
): LiveBiliPaiChipColors {
    return LiveBiliPaiChipColors(
        selectedContainerColor = selectedContainer,
        selectedContentColor = selectedContent,
        unselectedContainerColor = Color.Transparent,
        unselectedContentColor = unselectedContent
    )
}

fun resolveLiveBiliPaiChatBubbleTokens(
    isOverlay: Boolean,
    isDark: Boolean
): LiveBiliPaiChatBubbleTokens {
    val backgroundAlpha = when {
        isOverlay -> 0.4f
        else -> 0.08f
    }
    val nameAlpha = if (isOverlay) 0.90f else 0.60f
    return LiveBiliPaiChatBubbleTokens(
        cornerRadiusDp = 14,
        horizontalPaddingDp = 10,
        verticalPaddingDp = 4,
        fontSizeSp = 14,
        backgroundAlpha = backgroundAlpha,
        nameAlpha = nameAlpha
    )
}

fun shouldRenderLiveDanmaku(
    text: String,
    emoticonUrl: String?
): Boolean {
    return text.isNotBlank() || !emoticonUrl.isNullOrBlank()
}

fun shouldRenderLiveDanmakuImageEmoticon(emoticonUrl: String?): Boolean {
    return !emoticonUrl.isNullOrBlank()
}

fun shouldStopLivePlaybackOnRouteDispose(isChangingConfigurations: Boolean): Boolean {
    return !isChangingConfigurations
}

fun resolveLiveInteractionSegmentedControlSpec(
    compactChrome: CompactCapsuleChromeSpec,
): LiveInteractionSegmentedControlSpec {
    return LiveInteractionSegmentedControlSpec(
        horizontalPaddingDp = compactChrome.chipHorizontalPaddingDp,
        verticalPaddingDp = 2,
        heightDp = compactChrome.primaryHeightDp,
        indicatorHeightDp = com.android.purebilibili.core.ui.roundMatchedLiquidIndicatorHeightDp(
            compactChrome.primaryHeightDp.toFloat()
        ),
        labelFontSizeSp = 14
    )
}

fun resolveLandscapeLiveChatVisualSpec(): LandscapeLiveChatVisualSpec {
    return LandscapeLiveChatVisualSpec(
        headerFontSizeSp = 13,
        subtitleFontSizeSp = 11,
        medalFontSizeSp = 9,
        messageFontSizeSp = 14,
        horizontalPaddingDp = 12,
        verticalPaddingDp = 10,
        medalHorizontalPaddingDp = 3,
        medalVerticalPaddingDp = 0.5f,
    )
}

fun resolveLiveMedalColor(colorInt: Int): Color {
    return if (colorInt != 0) Color(colorInt) else LiveStatusPalette.MedalFallback
}

fun resolveLiveSuperChatColor(colorInt: Int): Color {
    return if (colorInt != 0) Color(colorInt) else LiveStatusPalette.SuperChatFallback
}

fun resolveLiveMedalBadgeVisualSpec(): LiveMedalBadgeVisualSpec {
    return LiveMedalBadgeVisualSpec(
        verticalPaddingDp = 0.5f,
        dividerWidthDp = 0.5f,
        heightDp = 16,
        cornerRadiusDp = 4,
        horizontalPaddingDp = 4,
        fontSizeSp = 10,
    )
}

fun resolveLiveLevelColor(level: Int): Color = when {
    level >= 40 -> LiveStatusPalette.LevelHigh
    level >= 20 -> LiveStatusPalette.LevelMedium
    else -> LiveStatusPalette.LevelLow
}

fun resolveLiveBiliPaiRoomColorTokens(
    inputOverlayColor: Color = LiveStatusPalette.MediaContent,
    inputContentColor: Color = LiveStatusPalette.InputContent,
): LiveBiliPaiRoomColorTokens {
    return LiveBiliPaiRoomColorTokens(
        baseBackgroundColor = LiveStatusPalette.MediaScrim,
        backdropImageAlpha = 0.60f,
        inputContainerAlpha = 0.10f,
        inputOverlayColor = inputOverlayColor,
        inputContentColor = inputContentColor
    )
}
