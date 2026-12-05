// Shared BottomBar helpers/specs uplifted from BottomBar.kt for :shared-feature & desktop KMP
package com.android.purebilibili.feature.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow as ComposeTextShadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow as ComposeShadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset
import com.android.purebilibili.core.store.BottomBarSearchAutoExpandMode
import com.android.purebilibili.core.store.BottomBarSearchLayoutMode
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.BottomBarColors
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.iOSRed
import com.android.purebilibili.core.theme.iOSSystemGray
import com.android.purebilibili.core.theme.iOSSystemGray3
import com.android.purebilibili.core.theme.iOSSystemGray6
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppInteractionColors
import com.android.purebilibili.core.ui.AppNavigationColorRole
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.BottomBarReferencePressedScale
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.OpticalContrastPalette
import com.android.purebilibili.core.ui.ProvideAppHapticScene
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import com.android.purebilibili.core.ui.animation.LocalLiquidIndicatorWobbleEnabled
import com.android.purebilibili.core.ui.animation.liquidIndicatorShapeProgress
import com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY
import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.appTextStyleWithLineHeightStyle
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.blur.BlurStyles
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.LocalAppGlassContainer
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.components.AppElasticPressState
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPlatformNavigationBarDisplayMode
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appSearchElasticPress
import com.android.purebilibili.core.ui.components.appTabularNumberTextStyle
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.motion.BottomBarMotionSpec
import com.android.purebilibili.core.ui.motion.resolveBottomBarMotionSpec
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.ui.resolveAppSearchGlyphOpticalScale
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorHeightDp
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.common.FeatureDrawableIcons
import com.android.purebilibili.feature.common.featureString
import com.android.purebilibili.feature.home.HomeVisualPalette
import com.android.purebilibili.feature.home.components.liquid.InnerShadow as MiuixInnerShadow
import com.android.purebilibili.feature.home.components.liquid.innerShadow as miuixInnerShadow
import com.android.purebilibili.feature.home.components.liquid.lens as miuixLens
import com.android.purebilibili.feature.home.components.liquid.vibrancy as miuixVibrancy
import com.android.purebilibili.feature.home.platformNavigationBarsIgnoringVisibility
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur as miuixBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop as miuixDrawBackdrop
import com.android.purebilibili.core.ui.rememberAppSearchIcon
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val iosIndicatorSpecular = EdgeStroke(
    width = AppSpacingTokens.Micro / 2,
    bevel = AppSpacingTokens.Micro,
    color = OpticalContrastPalette.Highlight.copy(alpha = 0.12f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f, OpticalContrastPalette.Highlight),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, OpticalContrastPalette.Highlight, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

@Composable
fun resolveBottomNavItemLabel(
    item: BottomNavItem,
    customLabels: Map<String, String> = emptyMap(),
): String {
    val custom = customLabels[item.name]?.takeIf(String::isNotBlank)
    if (custom != null) return custom
    return when (item) {
        BottomNavItem.HOME -> featureString("bottom_nav_home", "推荐")
        BottomNavItem.DYNAMIC -> featureString("bottom_nav_dynamic", "动态")
        BottomNavItem.STORY -> featureString("bottom_nav_story", "刷视频")
        BottomNavItem.HISTORY -> featureString("bottom_nav_history", "历史")
        BottomNavItem.LISTEN_VIDEO -> featureString("bottom_nav_listen_video", "听视频")
        BottomNavItem.PROFILE -> featureString("bottom_nav_profile", "我的")
        BottomNavItem.FAVORITE -> featureString("bottom_nav_favorite", "收藏")
        BottomNavItem.FAVORITE_SUBSCRIBED -> featureString("bottom_nav_favorite_subscribed", "追更合集")
        BottomNavItem.SUBSCRIPTIONS -> featureString("bottom_nav_subscriptions", "订阅")
        BottomNavItem.LIVE -> featureString("bottom_nav_live", "直播")
        BottomNavItem.WATCHLATER -> featureString("bottom_nav_watch_later", "稍后看")
        BottomNavItem.SETTINGS -> featureString("bottom_nav_settings", "设置")
        BottomNavItem.PLUGINS -> featureString("plugins_center_title", "插件中心 (Beta)")
    }
}

@Composable
fun resolveBottomNavItemContentDescription(item: BottomNavItem): String = when (item) {
    BottomNavItem.HOME -> featureString("bottom_nav_home", "推荐")
    BottomNavItem.DYNAMIC -> featureString("bottom_nav_dynamic", "动态")
    BottomNavItem.STORY -> featureString("bottom_nav_story", "刷视频")
    BottomNavItem.HISTORY -> featureString("bottom_nav_history_desc", "历史记录")
    BottomNavItem.LISTEN_VIDEO -> featureString("bottom_nav_listen_video_desc", "听视频音乐资料页")
    BottomNavItem.PROFILE -> featureString("bottom_nav_profile_desc", "个人中心")
    BottomNavItem.FAVORITE -> featureString("bottom_nav_favorite_desc", "收藏夹")
    BottomNavItem.FAVORITE_SUBSCRIBED -> featureString("bottom_nav_favorite_subscribed_desc", "追更收藏与合集")
    BottomNavItem.SUBSCRIPTIONS -> featureString("bottom_nav_subscriptions_desc", "订阅内容")
    BottomNavItem.LIVE -> featureString("bottom_nav_live", "直播")
    BottomNavItem.WATCHLATER -> featureString("bottom_nav_watch_later_desc", "稍后再看")
    BottomNavItem.SETTINGS -> featureString("bottom_nav_settings", "设置")
    BottomNavItem.PLUGINS -> featureString("plugins_center_title", "插件中心 (Beta)")
}

data class BottomBarLayoutPolicy(
    val horizontalPadding: Dp,
    val rowPadding: Dp,
    val maxBarWidth: Dp,
)

enum class Md3BottomBarDisplayMode {
    IconAndText,
    IconOnly,
    TextOnly,
}

data class Md3BottomBarFloatingChromeSpec(
    val cornerRadiusDp: Float,
    val horizontalOutsidePaddingDp: Float,
    val innerHorizontalPaddingDp: Float,
    val itemSpacingDp: Float,
    val shadowElevationDp: Float,
    val showDivider: Boolean,
)

data class MaterialDockedBottomBarItemColors(
    val selectedIconColor: Color,
    val selectedTextColor: Color,
    val indicatorColor: Color,
    val unselectedIconColor: Color,
    val unselectedTextColor: Color,
)

fun resolveMaterialDockedBottomBarItemColors(
    themePrimary: Color,
    onSurfaceVariant: Color,
    secondaryContainer: Color,
): MaterialDockedBottomBarItemColors = MaterialDockedBottomBarItemColors(
    selectedIconColor = themePrimary,
    selectedTextColor = themePrimary,
    indicatorColor = secondaryContainer,
    unselectedIconColor = onSurfaceVariant,
    unselectedTextColor = onSurfaceVariant,
)

fun resolveDockedBottomBarIndicatorColor(
    defaultColor: Color,
    hasUiSkinDecoration: Boolean,
): Color = if (hasUiSkinDecoration) Color.Transparent else defaultColor

fun resolveFloatingBottomBarContainerColor(
    defaultColor: Color,
    mode: FloatingBottomBarMode,
    hasUiSkinDecoration: Boolean,
): Color = if (mode == FloatingBottomBarMode.None && hasUiSkinDecoration) {
    Color.Transparent
} else {
    defaultColor
}

fun resolveBiliPaiFloatingContainerColor(
    defaultColor: Color,
    usePlainMiuixFloatingBar: Boolean,
    mode: FloatingBottomBarMode,
    hasUiSkinDecoration: Boolean,
): Color = if (usePlainMiuixFloatingBar && !hasUiSkinDecoration) {
    defaultColor.copy(alpha = 1f)
} else {
    resolveFloatingBottomBarContainerColor(
        defaultColor = defaultColor,
        mode = mode,
        hasUiSkinDecoration = hasUiSkinDecoration,
    )
}

fun resolveMd3BottomBarFloatingChromeSpec(isFloating: Boolean): Md3BottomBarFloatingChromeSpec {
    return if (isFloating) {
        Md3BottomBarFloatingChromeSpec(
            cornerRadiusDp = 50f,
            horizontalOutsidePaddingDp = 36f,
            innerHorizontalPaddingDp = 12f,
            itemSpacingDp = 12f,
            shadowElevationDp = 1f,
            showDivider = false,
        )
    } else {
        Md3BottomBarFloatingChromeSpec(
            cornerRadiusDp = 0f,
            horizontalOutsidePaddingDp = 0f,
            innerHorizontalPaddingDp = 0f,
            itemSpacingDp = 0f,
            shadowElevationDp = 0f,
            showDivider = true,
        )
    }
}

fun resolveMd3BottomBarDisplayMode(labelMode: Int): Md3BottomBarDisplayMode =
    when (normalizeBottomBarLabelMode(labelMode)) {
        1 -> Md3BottomBarDisplayMode.IconOnly
        2 -> Md3BottomBarDisplayMode.TextOnly
        else -> Md3BottomBarDisplayMode.IconAndText
    }

fun shouldUseOfficialMd3FloatingToolbar(
    isFloating: Boolean,
    liquidGlassEnabled: Boolean,
): Boolean = isFloating && !liquidGlassEnabled

data class AndroidNativeBottomBarTuning(
    val cornerRadiusDp: Float,
    val shellShadowElevationDp: Float,
    val shellBlurRadiusDp: Float,
    val shellSurfaceAlpha: Float,
    val outerHorizontalPaddingDp: Float,
    val innerHorizontalPaddingDp: Float,
    val indicatorHeightDp: Float,
    val indicatorLensRadiusDp: Float,
)

enum class SharedFloatingBottomBarIconStyle {
    MATERIAL,
    MIUIX,
}

data class AndroidNativeIndicatorSpec(
    val usesLens: Boolean,
    val captureTintedContentLayer: Boolean,
)

fun resolveSharedBottomBarCapsuleShape(): Shape = AppShapes.SelectionIndicator

fun resolveBiliPaiFloatingBottomBarContentPadding(): Dp = AppSpacingTokens.Medium

fun resolveBiliPaiFloatingBottomBarMinWidth(): Dp = 150.dp

fun resolveBiliPaiFloatingBottomBarWidth(
    containerWidth: Dp,
    itemCount: Int,
    minEdgePadding: Dp,
    labelMode: Int = 0,
    cornerRadius: Dp = AppSpacingTokens.DoubleExtraLarge,
): Dp {
    val safeItemCount = itemCount.coerceAtLeast(1)
    val contentPadding = resolveBiliPaiFloatingBottomBarContentPadding()
    val minimumItemWidth = cornerRadius.coerceAtLeast(AppSpacingTokens.None) * 2
    val contentPreferredItemWidth = when (normalizeBottomBarLabelMode(labelMode)) {
        1 -> minimumItemWidth
        2 -> AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall
        else -> AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge + AppSpacingTokens.ExtraSmall
    }
    val preferredItemWidth = maxOf(contentPreferredItemWidth, minimumItemWidth)
    val preferredWidth = (preferredItemWidth * safeItemCount) + (contentPadding * 2)
    val minimumWidth = (minimumItemWidth * safeItemCount) + (contentPadding * 2)
    val widthCap = (containerWidth - (minEdgePadding * 2)).coerceAtLeast(minimumWidth)
    return minOf(preferredWidth, widthCap)
        .coerceAtLeast(resolveBiliPaiFloatingBottomBarMinWidth())
        .coerceAtMost(containerWidth)
}

fun resolveBiliPaiBottomBarItemSlotWidth(
    dockWidth: Dp,
    horizontalPadding: Dp,
    itemCount: Int,
): Dp {
    val safeItemCount = itemCount.coerceAtLeast(1)
    return ((dockWidth - (horizontalPadding * 2)) / safeItemCount)
        .coerceAtLeast(AppSpacingTokens.None)
}

fun resolveBiliPaiBottomBarItemCenterX(
    itemIndex: Int,
    itemWidth: Dp,
    horizontalPadding: Dp,
): Dp {
    val safeIndex = itemIndex.coerceAtLeast(0)
    return horizontalPadding + (itemWidth * safeIndex) + (itemWidth / 2f)
}

data class BiliPaiBottomBarSearchLayout(
    val dockWidth: Dp,
    val searchWidth: Dp,
    val gap: Dp,
    val minimumIndicatorWidth: Dp,
    val indicatorReferenceWidth: Dp,
)

fun resolveBiliPaiBottomBarSearchCircleSize(): Dp =
    AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small

fun resolveBiliPaiExpandedHomeIconSize(): Dp = AppSpacingTokens.ExtraLarge + AppSpacingTokens.ExtraSmall

fun resolveBiliPaiExpandedHomeIconScale(): Float = 0.92f

fun resolveBiliPaiBottomBarSearchFieldExpanded(
    searchExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode,
): Boolean = searchExpanded && searchLayoutMode == BottomBarSearchLayoutMode.HOME_AND_SEARCH

fun resolveBiliPaiBottomBarSearchLayout(
    containerWidth: Dp,
    itemCount: Int,
    minEdgePadding: Dp,
    searchEnabled: Boolean,
    searchExpanded: Boolean,
    labelMode: Int = 0,
    cornerRadius: Dp = AppSpacingTokens.DoubleExtraLarge,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
): BiliPaiBottomBarSearchLayout {
    val baseDockWidth = resolveBiliPaiFloatingBottomBarWidth(
        containerWidth = containerWidth,
        itemCount = itemCount,
        minEdgePadding = minEdgePadding,
        labelMode = labelMode,
        cornerRadius = cornerRadius,
    )
    if (!searchEnabled) {
        return BiliPaiBottomBarSearchLayout(
            dockWidth = baseDockWidth,
            searchWidth = AppSpacingTokens.None,
            gap = AppSpacingTokens.None,
            minimumIndicatorWidth = AppSpacingTokens.None,
            indicatorReferenceWidth = resolveBiliPaiBottomBarItemSlotWidth(
                dockWidth = baseDockWidth,
                horizontalPadding = resolveBiliPaiFloatingBottomBarContentPadding(),
                itemCount = itemCount,
            ),
        )
    }

    val gap = AppSpacingTokens.Small
    val paddedAvailable = (containerWidth - (minEdgePadding * 2)).coerceAtLeast(AppSpacingTokens.None)
    val fullAvailable = containerWidth.coerceAtLeast(AppSpacingTokens.None)
    val searchCircleSize = resolveBiliPaiBottomBarSearchCircleSize()
    val collapsedSearchWidth = searchCircleSize
    val compactHomeDockSize = searchCircleSize
    val expandedSearchWidth = minOf(
        AppSpacingTokens.TripleExtraLarge * 6 - AppSpacingTokens.Small,
        (paddedAvailable - compactHomeDockSize - gap).coerceAtLeast(
            AppSpacingTokens.TripleExtraLarge * 3 + AppSpacingTokens.DoubleExtraLarge
        ),
    )
    val useCompactLayout = searchLayoutMode == BottomBarSearchLayoutMode.HOME_AND_SEARCH
    val targetSearchWidth = if (useCompactLayout && searchExpanded) expandedSearchWidth else collapsedSearchWidth
    val targetDockWidth = if (useCompactLayout && searchExpanded) {
        minOf(
            compactHomeDockSize,
            (paddedAvailable - targetSearchWidth - gap).coerceAtLeast(AppSpacingTokens.None),
        )
    } else {
        minOf(
            baseDockWidth,
            (fullAvailable - targetSearchWidth - gap).coerceAtLeast(AppSpacingTokens.None),
        )
    }
    return BiliPaiBottomBarSearchLayout(
        dockWidth = targetDockWidth,
        searchWidth = targetSearchWidth,
        gap = gap,
        minimumIndicatorWidth = AppSpacingTokens.None,
        indicatorReferenceWidth = resolveBiliPaiBottomBarItemSlotWidth(
            dockWidth = baseDockWidth,
            horizontalPadding = resolveBiliPaiFloatingBottomBarContentPadding(),
            itemCount = itemCount,
        ),
    )
}

fun resolveBiliPaiBottomBarDockHeight(
    searchExpanded: Boolean,
    hasUiSkinDecoration: Boolean = false,
    nativeMiuixNavigation: Boolean = false,
): Dp {
    return if (nativeMiuixNavigation && !hasUiSkinDecoration) {
        52.dp
    } else if (hasUiSkinDecoration) {
        resolveBottomBarSkinDockHeight()
    } else if (searchExpanded) {
        resolveBiliPaiBottomBarSearchCircleSize()
    } else {
        resolveBiliPaiBottomBarSearchCircleSize()
    }
}

fun resolveBiliPaiBottomBarIndicatorHeight(dockHeight: Dp): Dp {
    val scaledHeight = resolveMatchedLiquidIndicatorHeightDp(dockHeight.value)
    return minOf(dockHeight, scaledHeight.coerceAtLeast(1f).dp)
}

fun resolveBiliPaiBottomBarSearchHeight(searchExpanded: Boolean): Dp {
    return if (searchExpanded) {
        AppChromeSizeTokens.MinimumTouchTarget
    } else {
        resolveBiliPaiBottomBarSearchCircleSize()
    }
}

fun resolveBottomBarRefractionCaptureWidth(
    dockWidth: Dp,
    launchAdjustedSearchGap: Dp,
    searchWidth: Dp,
    searchEnabled: Boolean,
): Dp = if (searchEnabled) dockWidth + launchAdjustedSearchGap + searchWidth else dockWidth

private const val BottomBarTransientAlphaThreshold = 0.001f

fun shouldAutoExpandBottomBarSearchAtThreshold(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    autoExpandMode: BottomBarSearchAutoExpandMode,
    isPastTopThreshold: Boolean,
): Boolean {
    if (!bottomBarSearchEnabled || currentItem != BottomNavItem.HOME) return false
    return when (autoExpandMode) {
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP -> !isPastTopThreshold
        BottomBarSearchAutoExpandMode.EXPAND_WHEN_SCROLLING_DOWN -> isPastTopThreshold
        BottomBarSearchAutoExpandMode.DISABLED -> false
    }
}

fun shouldAutoExpandBottomBarSearch(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    autoExpandMode: BottomBarSearchAutoExpandMode,
    scrollOffsetPx: Float,
): Boolean = shouldAutoExpandBottomBarSearchAtThreshold(
    currentItem = currentItem,
    bottomBarSearchEnabled = bottomBarSearchEnabled,
    autoExpandMode = autoExpandMode,
    isPastTopThreshold = scrollOffsetPx > 32f,
)

fun resolveBottomBarSearchEnabledForItem(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
): Boolean = bottomBarSearchEnabled && currentItem == BottomNavItem.HOME

fun shouldReserveBottomBarSearchLayout(bottomBarSearchEnabled: Boolean): Boolean = bottomBarSearchEnabled

fun resolveBottomBarVisibleItemsForSearchMode(
    visibleItems: List<BottomNavItem>,
    bottomBarSearchEnabled: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
): List<BottomNavItem> = visibleItems

enum class BottomBarSearchExpansionOverride {
    FOLLOW_AUTO,
    EXPANDED,
    COLLAPSED,
}

fun resolveEffectiveBottomBarSearchExpanded(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    shouldAutoExpand: Boolean,
    expansionOverride: BottomBarSearchExpansionOverride,
): Boolean {
    if (!bottomBarSearchEnabled || currentItem != BottomNavItem.HOME) return false
    return when (expansionOverride) {
        BottomBarSearchExpansionOverride.FOLLOW_AUTO -> shouldAutoExpand
        BottomBarSearchExpansionOverride.EXPANDED -> true
        BottomBarSearchExpansionOverride.COLLAPSED -> false
    }
}

fun resolveBottomBarSearchExpansionOverrideOnNavItemClick(
    currentItem: BottomNavItem,
    clickedItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    effectiveSearchExpanded: Boolean,
): BottomBarSearchExpansionOverride? = null

fun resolveBottomBarSearchExpansionOverrideOnSearchClick(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    effectiveSearchExpanded: Boolean,
    searchLayoutMode: BottomBarSearchLayoutMode = BottomBarSearchLayoutMode.FULL_DOCK,
): BottomBarSearchExpansionOverride? {
    if (
        !bottomBarSearchEnabled ||
        currentItem != BottomNavItem.HOME ||
        searchLayoutMode != BottomBarSearchLayoutMode.HOME_AND_SEARCH
    ) {
        return null
    }
    return if (effectiveSearchExpanded) {
        BottomBarSearchExpansionOverride.COLLAPSED
    } else {
        BottomBarSearchExpansionOverride.EXPANDED
    }
}

fun shouldResetBottomBarSearchExpansionOverride(
    currentItem: BottomNavItem,
    bottomBarSearchEnabled: Boolean,
    shouldAutoExpand: Boolean,
    isPastTopThreshold: Boolean,
): Boolean = !bottomBarSearchEnabled ||
    currentItem != BottomNavItem.HOME ||
    (currentItem == BottomNavItem.HOME && !shouldAutoExpand && isPastTopThreshold)

fun resolveBottomBarSearchExpansionOverrideAfterSubmit(hasKeyword: Boolean): BottomBarSearchExpansionOverride? =
    if (hasKeyword) BottomBarSearchExpansionOverride.COLLAPSED else null

fun shouldRequestBottomBarSearchIme(pendingUserImeRequest: Boolean): Boolean = pendingUserImeRequest

fun shouldDismissBottomBarSearchImeOnScroll(isScrolling: Boolean, isSearchExpanded: Boolean): Boolean =
    isScrolling && isSearchExpanded

fun shouldRenderBottomBarRefractionCapture(
    glassEnabled: Boolean,
    hasBackdrop: Boolean,
    captureProgress: Float,
    isTransitionRunning: Boolean = false,
    isFeedScrollInProgress: Boolean = false,
    isBottomBarInteractionActive: Boolean = false,
): Boolean {
    if (!glassEnabled || !hasBackdrop || captureProgress <= BottomBarTransientAlphaThreshold) return false
    if (isTransitionRunning) return isBottomBarInteractionActive
    return shouldRenderBottomBarHeavyInteractiveEffects(
        isTransitionRunning = isTransitionRunning,
        isBottomBarInteractionActive = isBottomBarInteractionActive,
        progress = captureProgress,
    )
}

fun shouldRenderBottomBarIndicatorBackdrop(
    glassEnabled: Boolean,
    hasContentBackdrop: Boolean,
    indicatorProgress: Float,
    isTransitionRunning: Boolean = false,
    isBottomBarInteractionActive: Boolean = false,
    allowIdleGlassEffect: Boolean = false,
    allowTransitionIndicatorPulse: Boolean = false,
): Boolean {
    if (!glassEnabled || !hasContentBackdrop) return false
    if (isTransitionRunning && !allowTransitionIndicatorPulse) return false
    if (allowIdleGlassEffect && indicatorProgress > BottomBarTransientAlphaThreshold) return true
    if (allowTransitionIndicatorPulse && indicatorProgress > BottomBarTransientAlphaThreshold) return true
    return shouldRenderBottomBarHeavyInteractiveEffects(
        isTransitionRunning = isTransitionRunning,
        isBottomBarInteractionActive = isBottomBarInteractionActive,
        progress = indicatorProgress,
    )
}

fun shouldRenderBottomBarHeavyInteractiveEffects(
    isTransitionRunning: Boolean,
    isBottomBarInteractionActive: Boolean,
    progress: Float,
): Boolean {
    if (isTransitionRunning) return false
    return isBottomBarInteractionActive && progress > BottomBarTransientAlphaThreshold
}

fun shouldUseBottomBarCombinedIndicatorBackdrop(preset: BottomBarLiquidGlassPreset): Boolean =
    when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> true
    }

fun shouldUseBottomBarIndicatorLens(preset: BottomBarLiquidGlassPreset): Boolean =
    when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> true
    }

fun shouldComposeBottomBarDockContent(
    dockContentAlpha: Float,
    effectiveSearchExpanded: Boolean,
): Boolean = !effectiveSearchExpanded || dockContentAlpha > BottomBarTransientAlphaThreshold

fun resolveAndroidNativeBottomBarTuning(
    blurEnabled: Boolean,
    darkTheme: Boolean,
): AndroidNativeBottomBarTuning = AndroidNativeBottomBarTuning(
    cornerRadiusDp = 32f,
    shellShadowElevationDp = if (darkTheme) 0.6f else 0.8f,
    shellBlurRadiusDp = if (blurEnabled) 12f else 0f,
    shellSurfaceAlpha = if (blurEnabled) 0.4f else 1f,
    outerHorizontalPaddingDp = 20f,
    innerHorizontalPaddingDp = 4f,
    indicatorHeightDp = 56f,
    indicatorLensRadiusDp = 24f,
)

fun resolveAndroidNativeBottomBarContainerColor(
    surfaceColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
): Color = resolveBottomBarGlassMaterialContainerColor(
    surfaceColor = surfaceColor,
    preset = liquidGlassPreset,
    glassEnabled = glassEnabled,
    fallbackAlpha = tuning.shellSurfaceAlpha,
    liquidGlassTuning = liquidGlassTuning,
)

fun resolveAndroidNativeFloatingBottomBarContainerColor(
    surfaceColor: Color,
    tuning: AndroidNativeBottomBarTuning,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    blurIntensity: BlurIntensity,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    globalWallpaperVisible: Boolean = false,
): Color {
    val resolvedColor = if (glassEnabled) {
        resolveAndroidNativeBottomBarContainerColor(
            surfaceColor = surfaceColor,
            tuning = tuning,
            glassEnabled = true,
            liquidGlassPreset = liquidGlassPreset,
            liquidGlassTuning = liquidGlassTuning,
        )
    } else {
        resolveBottomBarSurfaceColor(
            surfaceColor = surfaceColor,
            blurEnabled = blurEnabled,
            blurIntensity = blurIntensity,
        )
    }
    if (!globalWallpaperVisible || resolvedColor.alpha == 0f) return resolvedColor
    val protectiveColor = resolveGlobalWallpaperProtectiveColor(
        baseColor = surfaceColor,
        lightAlpha = 0.68f,
        darkAlpha = 0.74f,
    )
    return resolvedColor.copy(alpha = maxOf(resolvedColor.alpha, protectiveColor.alpha))
}

fun resolveBottomBarIndicatorEffectsEnabled(
    liquidGlassEnabled: Boolean,
    blurEnabled: Boolean,
): Boolean = liquidGlassEnabled || blurEnabled

fun shouldUseBottomBarCaptureLens(liquidGlassEnabled: Boolean): Boolean = liquidGlassEnabled

fun resolveBiliPaiBottomBarShellColor(
    containerColor: Color,
    liquidGlassEnabled: Boolean,
    darkTheme: Boolean,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
): Color = if (liquidGlassEnabled) {
    resolveBiliPaiBottomBarContainerColor(
        darkTheme = darkTheme,
        liquidGlassTuning = liquidGlassTuning,
        surfaceColor = containerColor,
    )
} else {
    containerColor
}

fun shouldBlurBiliPaiBottomBarShell(blurEnabled: Boolean): Boolean = blurEnabled

fun shouldUseAndroidNativeFloatingHazeBlur(
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    hasHazeState: Boolean,
    sdkInt: Int = platformSdkInt(),
): Boolean = blurEnabled &&
    !glassEnabled &&
    hasHazeState &&
    shouldAllowRenderEffectBackedHazeEffect(sdkInt)

fun shouldRenderBottomBarLiquidGlassEffects(
    glassEnabled: Boolean,
    forceLowBlurBudget: Boolean,
): Boolean = glassEnabled && !forceLowBlurBudget

fun shouldUsePlainMiuixFloatingBar(
    glassEnabled: Boolean,
    blurEnabled: Boolean,
): Boolean = !glassEnabled && !blurEnabled

@Composable
fun Modifier.biliPaiMiuixFloatingDockSurface(
    shape: Shape,
    backdrop: MiuixBackdrop?,
    containerColor: Color,
    blurEnabled: Boolean,
    glassEnabled: Boolean,
    drawShellLens: Boolean = true,
    shellLensIntensity: Float = 1f,
    blurRadius: Dp,
    hazeState: HazeState?,
    motionTier: MotionTier,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    isScrolling: Boolean = false,
    materialScrollProgress: Float = 0f,
    materialMotionProgress: Float = 0f,
    interactionState: AppElasticPressState? = null,
    materialPressProgress: Float = 0f,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
): Modifier {
    val effectiveForceLowBlurBudget = forceLowBlurBudget
    val materialBlur = rememberMaterialBackdropBlur(liquidGlassTuning)
    val isDarkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.background())
    val renderGlassEffects = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = glassEnabled,
        forceLowBlurBudget = effectiveForceLowBlurBudget,
    )
    val parentGlass = LocalAppGlassContainer.current.takeIf { renderGlassEffects }
    val samplingBackdrop = if (parentGlass != null) parentGlass.backdrop else backdrop
    val inheritShellOptics = parentGlass != null
    val inheritDeformation = parentGlass?.ownsDeformation == true
    val useHazeBlur = shouldUseAndroidNativeFloatingHazeBlur(
        glassEnabled = renderGlassEffects,
        blurEnabled = blurEnabled,
        hasHazeState = hazeState != null,
    )
    val materialSpec = resolveBottomBarGlassMaterialSpec(
        preset = liquidGlassPreset,
        isDarkTheme = isDarkTheme,
        isScrolling = isScrolling,
        scrollProgress = materialScrollProgress,
        glassEnabled = renderGlassEffects,
        motionProgress = materialMotionProgress,
        pressProgress = materialPressProgress,
        liquidGlassTuning = liquidGlassTuning,
    )
    val gravityGate = if (renderGlassEffects) rememberDecorativeAnimationGate() else null
    val effectiveShellLensIntensity = if (inheritShellOptics) 0f else shellLensIntensity.coerceIn(0f, 1f)
    val baseHighlight = if (renderGlassEffects) {
        rememberBiliPaiGravityHighlight(
            iosIndicatorSpecular,
            extraDegrees = -45f,
            active = samplingBackdrop != null && effectiveShellLensIntensity > 0f && gravityGate?.active == true,
        )
    } else {
        null
    }
    val hasBackdrop = samplingBackdrop != null && (renderGlassEffects || blurEnabled)
    val hasHazeBlur = !hasBackdrop && useHazeBlur && hazeState != null

    val backdropShape = remember(shape) { { shape } }
    val backdropEffects = remember(
        materialBlur, renderGlassEffects, blurEnabled, blurRadius, drawShellLens, inheritShellOptics,
        effectiveShellLensIntensity, materialSpec.vibrancy, materialSpec.blurRadiusDp,
        materialSpec.shellRefractionHeightDp, materialSpec.shellRefractionAmountDp,
        materialSpec.shellChromaticAberration, liquidGlassTuning.saturation,
    ) {
        val block: BackdropEffectScope.() -> Unit = {
            if (renderGlassEffects) {
                val resolvedShellRefractionAmountDp = if (drawShellLens) {
                    materialSpec.shellRefractionAmountDp * effectiveShellLensIntensity
                } else {
                    0f
                }
                padding = maxOf(
                    padding,
                    resolveFloatingDockEffectPaddingDp(
                        refractionAmountDp = resolvedShellRefractionAmountDp,
                        pressBloomDp = AppSpacingTokens.Large.value,
                    ).dp.toPx(),
                )
                if (materialSpec.vibrancy && !inheritShellOptics) {
                    miuixVibrancy(liquidGlassTuning.saturation)
                }
                if (!inheritShellOptics) {
                    val resolvedBlurRadius = materialSpec.blurRadiusDp?.dp ?: AppSpacingTokens.ExtraSmall
                    materialBlur(resolvedBlurRadius.toPx())
                }
                if (
                    drawShellLens &&
                    effectiveShellLensIntensity > 0f &&
                    materialSpec.shellRefractionHeightDp > 0f &&
                    materialSpec.shellRefractionAmountDp > 0f
                ) {
                    miuixLens(
                        refractionHeight = (materialSpec.shellRefractionHeightDp * effectiveShellLensIntensity).dp.toPx(),
                        refractionAmount = (materialSpec.shellRefractionAmountDp * effectiveShellLensIntensity).dp.toPx(),
                        chromaticAberration = materialSpec.shellChromaticAberration,
                    )
                }
            } else if (blurEnabled) {
                val resolvedBlurRadius = maxOf(blurRadius, 25.dp)
                val radiusPx = resolvedBlurRadius.toPx()
                miuixBlur(radiusPx, radiusPx)
            }
        }
        block
    }
    val drawBackdropRim = remember(
        baseHighlight, renderGlassEffects, materialSpec.highlightWidthScale, effectiveShellLensIntensity, backdropShape,
    ) {
        val block: DrawScope.() -> Unit = {
            if (renderGlassEffects && baseHighlight != null) {
                drawEdgeStroke(
                    backdropShape(),
                    baseHighlight.value,
                    0.75f * materialSpec.highlightWidthScale * effectiveShellLensIntensity,
                )
            }
        }
        block
    }
    val backdropLayer = remember(interactionState, renderGlassEffects, materialPressProgress, inheritDeformation) {
        val block: (GraphicsLayerScope.() -> Unit)? = if (inheritDeformation) null else interactionState?.layerBlock ?: if (renderGlassEffects) {
            {
                val width = size.width.coerceAtLeast(1f)
                val s = lerp(1f, 1f + AppSpacingTokens.Large.toPx() / width, materialPressProgress)
                scaleX = s
                scaleY = s
            }
        } else null
        block
    }
    val backdropSurface = remember(
        renderGlassEffects, containerColor, liquidGlassTuning.contentReadabilityScrimAlpha,
        isDarkTheme, materialSpec.foregroundTint, interactionState,
    ) {
        val block: DrawScope.() -> Unit = {
            if (renderGlassEffects) {
                drawRect(containerColor)
                if (liquidGlassTuning.contentReadabilityScrimAlpha > 0f) {
                    drawRect(
                        (if (isDarkTheme) Color.Black else Color.White).copy(
                            alpha = liquidGlassTuning.contentReadabilityScrimAlpha
                        )
                    )
                }
                if (materialSpec.foregroundTint.alpha > 0f) {
                    drawRect(materialSpec.foregroundTint)
                }
            } else {
                drawRect(containerColor.copy(alpha = 0.65f))
            }
            interactionState?.drawHighlight(this)
        }
        block
    }

    return this
        .then(gravityGate?.modifier ?: Modifier)
        .then(
            if (hasHazeBlur) {
                Modifier.unifiedBlur(
                    hazeState = hazeState,
                    shape = shape,
                    surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    motionTier = motionTier,
                    isScrolling = false,
                    isTransitionRunning = isTransitionRunning,
                    forceLowBudget = effectiveForceLowBlurBudget,
                )
            } else {
                Modifier
            }
        )
        .run {
            if (hasBackdrop) {
                this
                    .dropShadow(
                        shape = shape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = (if (isDarkTheme) 0.2f else 0.1f) * materialSpec.shadowAlphaScale,
                        ),
                    )
                    .miuixDrawBackdrop(
                        backdrop = samplingBackdrop,
                        shape = backdropShape,
                        effects = backdropEffects,
                        onDrawFront = drawBackdropRim,
                        layerBlock = backdropLayer,
                        onDrawSurface = backdropSurface,
                    )
                    .run {
                        val innerRimGlow = materialSpec.innerRimGlow
                        if (renderGlassEffects && innerRimGlow != null) {
                            miuixInnerShadow(shape = shape) {
                                MiuixInnerShadow(
                                    radius = innerRimGlow.radiusDp.dp,
                                    color = if (isDarkTheme) {
                                        OpticalContrastPalette.Highlight
                                    } else {
                                        OpticalContrastPalette.Shadow
                                    },
                                    alpha = innerRimGlow.alpha,
                                )
                            }
                        } else {
                            this
                        }
                    }
            } else if (hasHazeBlur) {
                this
                    .dropShadow(
                        shape = shape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = (if (isDarkTheme) 0.2f else 0.1f) * materialSpec.shadowAlphaScale,
                        ),
                    )
                    .background(containerColor.copy(alpha = 0.65f), shape)
            } else {
                this
                    .dropShadow(
                        shape = shape,
                        shadow = ComposeShadow(
                            radius = AppSpacingTokens.Small + AppSpacingTokens.Micro,
                            color = OpticalContrastPalette.Shadow,
                            alpha = if (isDarkTheme) 0.2f else 0.12f,
                        ),
                    )
                    .background(containerColor.copy(alpha = 1f), shape)
            }
        }
        .clip(shape)
}

fun resolveAndroidNativeIndicatorSpec(isMoving: Boolean): AndroidNativeIndicatorSpec =
    AndroidNativeIndicatorSpec(usesLens = isMoving, captureTintedContentLayer = isMoving)

fun resolveAndroidNativeIndicatorColor(themeColor: Color, darkTheme: Boolean): Color {
    val softened = lerpColor(
        start = themeColor,
        stop = OpticalContrastPalette.Highlight,
        fraction = if (darkTheme) 0.58f else 0.82f,
    )
    return softened.copy(alpha = if (darkTheme) 0.42f else 0.82f)
}

fun resolveAndroidNativeExportTintColor(
    themeColor: Color,
    darkTheme: Boolean,
    containerColor: Color = Color.Unspecified,
    glassEnabled: Boolean = false,
): Color = themeColor

data class BottomBarSkinContentColors(
    val selectedColor: Color,
    val unselectedColor: Color,
    val labelScrimColor: Color = Color.Transparent,
    val labelScrimAlpha: Float = 0f,
)

fun resolveFloatingBottomBarLabelColor(
    contentColor: Color,
    @Suppress("UNUSED_PARAMETER") hasSkinArtwork: Boolean,
): Color = contentColor

fun resolveEffectiveSkinBackdropReferenceColor(
    skinTrimTint: Color?,
    sampledTailLuminance: Float?,
): Color? {
    if (sampledTailLuminance != null) {
        val neutralSample = Color(sampledTailLuminance, sampledTailLuminance, sampledTailLuminance, 1f)
        return if (skinTrimTint != null && skinTrimTint != Color.Unspecified) {
            lerpColor(neutralSample, skinTrimTint.copy(alpha = 1f), 0.22f)
        } else {
            neutralSample
        }
    }
    return skinTrimTint?.takeUnless { it == Color.Unspecified }
}

fun resolveBottomBarSkinContentColors(
    selectedColor: Color,
    unselectedColor: Color,
    skinTrimTint: Color?,
): BottomBarSkinContentColors {
    if (skinTrimTint == null) {
        return BottomBarSkinContentColors(selectedColor = selectedColor, unselectedColor = unselectedColor)
    }
    val readableSelectedColor = resolveReadableBottomBarSkinForeground(selectedColor, skinTrimTint)
    val readableUnselectedColor = resolveReadableBottomBarSkinForeground(unselectedColor, skinTrimTint)
    val labelScrimColor = if (readableUnselectedColor.luminance() >= 0.5f) {
        OpticalContrastPalette.Shadow
    } else {
        OpticalContrastPalette.Highlight
    }
    return BottomBarSkinContentColors(
        selectedColor = readableSelectedColor,
        unselectedColor = readableUnselectedColor,
        labelScrimColor = labelScrimColor,
        labelScrimAlpha = 0f,
    )
}

fun resolveReadableBottomBarSkinForeground(
    preferredColor: Color,
    backgroundColor: Color,
): Color {
    val opaquePreferred = preferredColor.copy(alpha = 1f)
    if (bottomBarColorContrastRatio(opaquePreferred, backgroundColor) >= 3f) {
        return preferredColor
    }
    return listOf(OpticalContrastPalette.Shadow, OpticalContrastPalette.Highlight)
        .maxBy { candidate -> bottomBarColorContrastRatio(candidate, backgroundColor) }
}

private fun bottomBarColorContrastRatio(foreground: Color, background: Color): Float {
    val lighter = maxOf(foreground.luminance(), background.luminance())
    val darker = minOf(foreground.luminance(), background.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

@Composable
internal fun Modifier.bottomBarSkinLabelScrim(color: Color, alpha: Float): Modifier {
    if (alpha <= 0f) return this
    return this
        .clip(AppShapes.container(ContainerLevel.Chip))
        .background(color.copy(alpha = alpha.coerceIn(0f, 1f)))
        .padding(horizontal = AppSpacingTokens.ExtraSmall, vertical = AppSpacingTokens.Micro / 2)
}

fun resolveAndroidNativeIdleIndicatorSurfaceColor(darkTheme: Boolean): Color =
    if (darkTheme) OpticalContrastPalette.Highlight.copy(alpha = 0.1f)
    else OpticalContrastPalette.Shadow.copy(alpha = 0.1f)

fun resolveBiliPaiBottomBarContainerColor(
    darkTheme: Boolean,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    surfaceColor: Color? = null,
): Color {
    val surfaceContainer = surfaceColor ?: if (darkTheme) {
        HomeVisualPalette.BiliPaiDarkSurface
    } else {
        OpticalContrastPalette.Highlight
    }
    return surfaceContainer.copy(alpha = liquidGlassTuning.surfaceAlpha)
}

fun resolveBottomBarDarkTheme(backgroundColor: Color): Boolean = backgroundColor.luminance() < 0.5f

fun resolveBottomBarIdleIndicatorSurfaceColor(
    preset: BottomBarLiquidGlassPreset,
    darkTheme: Boolean,
): Color = resolveAndroidNativeIdleIndicatorSurfaceColor(darkTheme)

fun normalizeBottomBarLabelMode(requestedLabelMode: Int): Int = when (requestedLabelMode) {
    0, 1, 2 -> requestedLabelMode
    else -> 0
}

fun shouldShowBottomBarIcon(labelMode: Int): Boolean = when (normalizeBottomBarLabelMode(labelMode)) {
    2 -> false
    else -> true
}

const val BOTTOM_BAR_DYNAMIC_BADGE_DOT = -1

fun shouldShowBottomBarDynamicReminderBadge(
    item: BottomNavItem?,
    unreadCount: Int,
): Boolean = item == BottomNavItem.DYNAMIC && unreadCount != 0

fun formatBottomBarDynamicReminderBadge(unreadCount: Int): String? = when {
    unreadCount == BOTTOM_BAR_DYNAMIC_BADGE_DOT -> "•"
    unreadCount <= 0 -> null
    unreadCount > 99 -> "99+"
    else -> unreadCount.toString()
}

fun shouldShowBottomBarText(labelMode: Int): Boolean = when (normalizeBottomBarLabelMode(labelMode)) {
    1 -> false
    else -> true
}

data class BottomBarIndicatorPolicy(
    val widthDp: Float,
    val horizontalInsetDp: Float,
    val clampToBounds: Boolean,
    val edgeInsetDp: Float,
)

data class BottomBarIndicatorVisualPolicy(
    val isInMotion: Boolean,
    val shouldRefract: Boolean,
    val useNeutralTint: Boolean,
)

const val BOTTOM_BAR_REFRACTION_IDLE_HOLD_MS = 96L
const val BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET = BottomBarReferencePressedScale

fun resolveBottomBarCaptureSafeInsetDp(
    indicatorWidthDp: Float,
    refractionHeightDp: Float,
    refractionAmountDp: Float,
    panelOffsetDp: Float,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
): Float {
    val scaleOverflowDp = (indicatorWidthDp.coerceAtLeast(0f) * (dragScaleTarget.coerceAtLeast(1f) - 1f) / 2f)
    return scaleOverflowDp +
        maxOf(refractionHeightDp, refractionAmountDp).coerceAtLeast(0f) +
        abs(panelOffsetDp)
}

fun resolveBottomBarIndicatorVisualPolicyWithHold(
    basePolicy: BottomBarIndicatorVisualPolicy,
    keepRefractionLayerAlive: Boolean,
): BottomBarIndicatorVisualPolicy =
    if (basePolicy.shouldRefract || !keepRefractionLayerAlive) basePolicy
    else basePolicy.copy(shouldRefract = true)

data class BottomBarRefractionLayerPolicy(
    val captureTintedContentLayer: Boolean,
    val useCombinedBackdrop: Boolean,
)

data class BottomBarRefractionMotionProfile(
    val progress: Float,
    val exportPanelOffsetFraction: Float,
    val indicatorPanelOffsetFraction: Float,
    val visiblePanelOffsetFraction: Float,
    val visibleSelectionEmphasis: Float,
    val exportSelectionEmphasis: Float,
    val exportCaptureWidthScale: Float,
)

data class BottomBarPresetPanelOffsets(
    val visiblePanelOffsetPx: Float,
    val exportPanelOffsetPx: Float,
    val indicatorPanelOffsetPx: Float,
)

data class BottomBarBackdropPresetLensSpec(
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
)

data class BottomBarBackdropPresetProgress(
    val shellProgress: Float,
    val captureProgress: Float,
    val indicatorProgress: Float,
)

data class BottomBarSearchLaunchMorphSpec(
    val expandDurationMillis: Int,
    val postHandoffResetDelayMillis: Long,
)

fun resolveBottomBarSearchLaunchMorphSpec(): BottomBarSearchLaunchMorphSpec =
    BottomBarSearchLaunchMorphSpec(expandDurationMillis = 190, postHandoffResetDelayMillis = 40L)

data class BottomBarItemMotionVisual(
    val coverage: Float,
    val scale: Float,
) {
    val themeWeight: Float get() = coverage
    val useSelectedIcon: Boolean get() = coverage >= 0.5f
    val selectedIconAlpha: Float get() = coverage
}

data class BottomBarClickPulseMotion(
    val scaleX: State<Float>,
    val visibilityModifier: Modifier,
)

data class BottomBarIndicatorLayerTransform(
    val scaleX: Float,
    val scaleY: Float,
)

fun resolveBottomBarLiquidGlassLensProgress(
    motionProgress: Float,
    idleProgress: Float = 0f,
): Float = lerp(idleProgress.coerceIn(0f, 1f), 1f, motionProgress.coerceIn(0f, 1f))

fun resolveBottomBarLiquidGlassHighlightAlpha(motionProgress: Float): Float =
    resolveBottomBarLiquidGlassLensProgress(motionProgress = motionProgress, idleProgress = 0.22f)

fun resolveBottomBarIndicatorGlowAlpha(
    glassEnabled: Boolean,
    pressProgress: Float,
    motionProgress: Float = 0f,
): Float = if (!glassEnabled) 0f else maxOf(pressProgress, motionProgress).coerceIn(0f, 1f)

fun resolveBottomBarBackdropPresetCaptureLens(progress: Float): BottomBarBackdropPresetLensSpec {
    val clamped = progress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetLensSpec(refractionHeightDp = 24f * clamped, refractionAmountDp = 24f * clamped)
}

fun resolveBottomBarBackdropPresetIndicatorLens(progress: Float): BottomBarBackdropPresetLensSpec {
    val clamped = progress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetLensSpec(refractionHeightDp = 10f * clamped, refractionAmountDp = 14f * clamped)
}

fun resolveBottomBarBackdropPresetProgress(
    motionProgress: Float,
    verticalProgress: Float,
    pressProgress: Float,
): BottomBarBackdropPresetProgress {
    val clampedMotion = motionProgress.coerceIn(0f, 1f)
    val clampedPress = pressProgress.coerceIn(0f, 1f)
    return BottomBarBackdropPresetProgress(
        shellProgress = clampedPress,
        captureProgress = maxOf(clampedMotion, clampedPress * 0.72f),
        indicatorProgress = maxOf(clampedMotion, clampedPress),
    )
}

fun resolveBottomBarEffectiveBackdropPresetProgress(
    preset: BottomBarLiquidGlassPreset,
    motionProgress: Float,
    pressProgress: Float,
): BottomBarBackdropPresetProgress {
    val base = resolveBottomBarBackdropPresetProgress(motionProgress, 0f, pressProgress)
    return when (preset) {
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
        BottomBarLiquidGlassPreset.IOS26_REFINED -> base
    }
}

@Suppress("UNUSED_PARAMETER")
fun resolveBottomBarIndicatorLayerTransform(
    motionProgress: Float,
    velocityItemsPerSecond: Float,
    isDragging: Boolean = true,
    dragScaleProgress: Float = if (isDragging) 1f else 0f,
    dragScaleTransform: BottomBarIndicatorLayerTransform? = null,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
    motionSpec: BottomBarMotionSpec = resolveBottomBarMotionSpec(),
): BottomBarIndicatorLayerTransform {
    val clampedDragScaleProgress = dragScaleProgress.coerceIn(0f, 1f)
    val baseScale = lerp(1f, dragScaleTarget.coerceAtLeast(1f), clampedDragScaleProgress)
    val baseScaleX = dragScaleTransform?.scaleX ?: baseScale
    val baseScaleY = dragScaleTransform?.scaleY ?: baseScale
    val velocity = if (isDragging || clampedDragScaleProgress > 0f) velocityItemsPerSecond else 0f
    return BottomBarIndicatorLayerTransform(
        scaleX = LiquidIndicatorMotion.scaleX(baseScaleX, velocity),
        scaleY = LiquidIndicatorMotion.scaleY(baseScaleY, velocity),
    )
}

@Composable
fun rememberBottomBarIndicatorDragScaleProgress(isDragging: Boolean): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(isDragging) {
        progress.animateTo(
            targetValue = if (isDragging) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 250f, visibilityThreshold = 0.001f),
        )
    }
    return progress.asState()
}

@Composable
fun rememberBottomBarIndicatorLayerScaleTransform(
    active: Boolean,
    target: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
): State<BottomBarIndicatorLayerTransform> {
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    LaunchedEffect(active, target) {
        val resolvedTarget = if (active) target.coerceAtLeast(1f) else 1f
        launch { scaleX.animateTo(resolvedTarget, LiquidIndicatorMotion.scaleXSpec()) }
        launch { scaleY.animateTo(resolvedTarget, LiquidIndicatorMotion.scaleYSpec()) }
    }
    return remember(scaleX, scaleY) {
        derivedStateOf { BottomBarIndicatorLayerTransform(scaleX = scaleX.value, scaleY = scaleY.value) }
    }
}

fun resolveBottomBarVisualIndicatorPosition(rawPosition: Float, itemCount: Int): Float =
    if (itemCount <= 1) 0f else rawPosition.coerceIn(0f, (itemCount - 1).toFloat())

fun resolveBottomBarEdgeStrain(rawPosition: Float, itemCount: Int): Float {
    if (itemCount <= 1) return 0f
    val visualPosition = resolveBottomBarVisualIndicatorPosition(rawPosition, itemCount)
    return (rawPosition - visualPosition).coerceIn(-1f, 1f)
}

fun resolveBottomBarEdgeCompressionScaleX(edgeStrain: Float, maxCompression: Float = 0.035f): Float =
    1f - maxCompression * EaseOut.transform(abs(edgeStrain).coerceIn(0f, 1f))

@Composable
fun rememberBottomBarClickPulseTransform(
    pulseKey: Int,
    enabled: Boolean = true,
): BottomBarClickPulseMotion {
    val scaleX = remember { Animatable(1f, visibilityThreshold = 0.0001f) }
    val gate = rememberDecorativeAnimationGate()
    val currentPulseKey by rememberUpdatedState(pulseKey)
    val currentEnabled by rememberUpdatedState(enabled)
    LaunchedEffect(scaleX, gate) {
        var consumedKey = currentPulseKey
        snapshotFlow { Triple(currentPulseKey, gate.active, currentEnabled) }.collectLatest { (key, active, allowed) ->
            val newPulse = key != consumedKey
            consumedKey = key
            if (!active || !allowed || key <= 0) {
                scaleX.snapTo(1f)
            } else if (newPulse) {
                scaleX.animateTo(
                    targetValue = 1f,
                    animationSpec = bottomBarClickPulseMotionSpec(),
                    initialVelocity = -2.8f,
                )
            }
        }
    }
    return BottomBarClickPulseMotion(scaleX.asState(), gate.modifier)
}

@Suppress("UNUSED_PARAMETER")
fun resolveBottomBarItemCoverage(
    itemIndex: Int,
    indicatorPosition: Float,
    currentSelectedIndex: Int,
    motionProgress: Float,
): Float = (1f - abs(itemIndex.toFloat() - indicatorPosition)).coerceIn(0f, 1f)

fun resolveBottomBarItemMotionScale(
    coverage: Float,
    motionProgress: Float,
    maxScale: Float = 1.2f,
): Float {
    val progress = motionProgress.coerceIn(0f, 1f)
    if (progress <= 0f) return 1f
    return lerp(1f, maxScale, coverage.coerceIn(0f, 1f) * progress)
}

fun resolveBottomBarSampledItemMotionScale(
    coverage: Float,
    motionProgress: Float,
    pressProgress: Float,
    maxScale: Float = 1.2f,
): Float = maxOf(
    resolveBottomBarItemMotionScale(coverage, motionProgress, maxScale),
    resolveBottomBarItemMotionScale(1f, pressProgress, maxScale),
)

fun resolveBottomBarItemMotionVisual(
    itemIndex: Int,
    indicatorPosition: Float,
    currentSelectedIndex: Int,
    motionProgress: Float,
    selectionEmphasis: Float,
    maxScale: Float = 1.2f,
): BottomBarItemMotionVisual {
    val coverage = resolveBottomBarItemCoverage(itemIndex, indicatorPosition, currentSelectedIndex, motionProgress)
    return BottomBarItemMotionVisual(
        coverage = coverage,
        scale = resolveBottomBarItemMotionScale(coverage, motionProgress, maxScale),
    )
}

fun resolveBottomBarIndicatorVisualPolicy(
    position: Float,
    isDragging: Boolean,
    velocity: Float,
    useNeutralIndicatorTint: Boolean,
    motionSpec: BottomBarMotionSpec = resolveBottomBarMotionSpec(),
): BottomBarIndicatorVisualPolicy {
    val isFractional = abs(position - position.roundToInt().toFloat()) > 0.001f
    val isInMotion = isDragging || isFractional || abs(velocity) > motionSpec.refraction.movingVelocityThresholdPxPerSecond
    return BottomBarIndicatorVisualPolicy(
        isInMotion = isInMotion,
        shouldRefract = isInMotion,
        useNeutralTint = isInMotion && useNeutralIndicatorTint,
    )
}

fun resolveBottomBarRefractionLayerPolicy(
    isFloating: Boolean,
    isLiquidGlassEnabled: Boolean,
    indicatorVisualPolicy: BottomBarIndicatorVisualPolicy,
): BottomBarRefractionLayerPolicy {
    val captureTintedContentLayer = isFloating && isLiquidGlassEnabled && indicatorVisualPolicy.shouldRefract
    return BottomBarRefractionLayerPolicy(captureTintedContentLayer, captureTintedContentLayer)
}

fun resolveBottomBarRefractionMotionProfile(
    position: Float,
    velocity: Float,
    isDragging: Boolean,
    motionSpec: BottomBarMotionSpec = resolveBottomBarMotionSpec(),
): BottomBarRefractionMotionProfile {
    val signedFractionalOffset = position - position.roundToInt().toFloat()
    val fractionalProgress = (abs(signedFractionalOffset) * 2f).coerceIn(0f, 1f)
    val speedProgress = (abs(velocity) / motionSpec.refraction.speedProgressDivisorPxPerSecond).coerceIn(0f, 1f)
    val baseProgress = fractionalProgress.coerceAtLeast(speedProgress)
    val rawProgress = when {
        isDragging -> baseProgress.coerceAtLeast(motionSpec.refraction.dragProgressFloor)
        baseProgress > motionSpec.refraction.motionDeadzone -> baseProgress
        else -> 0f
    }
    if (rawProgress <= 0f) {
        return BottomBarRefractionMotionProfile(0f, 0f, 0f, 0f, 1f, 1f, 1f)
    }
    val progress = (rawProgress * rawProgress * (3f - 2f * rawProgress)).coerceIn(0f, 1f)
    val direction = when {
        abs(velocity) > 24f -> sign(velocity)
        abs(signedFractionalOffset) > 0.001f -> sign(signedFractionalOffset)
        else -> 0f
    }
    val panelOffsetFraction = direction * EaseOut.transform(progress)
    return BottomBarRefractionMotionProfile(
        progress = progress,
        exportPanelOffsetFraction = panelOffsetFraction * 0.5f,
        indicatorPanelOffsetFraction = panelOffsetFraction,
        visiblePanelOffsetFraction = panelOffsetFraction * 0.25f,
        visibleSelectionEmphasis = lerp(1f, 0.28f, progress),
        exportSelectionEmphasis = lerp(1f, 0.52f, progress),
        exportCaptureWidthScale = lerp(1f, 1.16f, progress),
    )
}

fun resolveBottomBarEffectiveRefractionMotionProfile(
    preset: BottomBarLiquidGlassPreset,
    profile: BottomBarRefractionMotionProfile,
): BottomBarRefractionMotionProfile = profile

fun resolveBottomBarPresetPanelOffsets(
    preset: BottomBarLiquidGlassPreset,
    rawPanelOffsetPx: Float,
): BottomBarPresetPanelOffsets = BottomBarPresetPanelOffsets(
    visiblePanelOffsetPx = rawPanelOffsetPx,
    exportPanelOffsetPx = rawPanelOffsetPx,
    indicatorPanelOffsetPx = rawPanelOffsetPx,
)

fun resolveBottomBarMovingIndicatorSurfaceColor(isDarkTheme: Boolean): Color =
    if (isDarkTheme) iOSSystemGray6 else OpticalContrastPalette.Highlight

fun resolveIosFloatingBottomIndicatorColor(
    themeColor: Color = Color.Unspecified,
    isDarkTheme: Boolean,
    visualPolicy: BottomBarIndicatorVisualPolicy,
    liquidGlassTuning: LiquidGlassTuning,
): Color = resolveBottomBarMovingIndicatorSurfaceColor(isDarkTheme).copy(alpha = liquidGlassTuning.indicatorTintAlpha)

data class FloatingBottomBarSelectionColors(
    val selectedContent: Color,
    val unselectedContent: Color,
    val indicatorSurface: Color?,
    val nativeMiuixNavigation: Boolean,
    val themedMiuixSelection: Boolean,
)

@Composable
fun rememberFloatingBottomBarSelectionColors(
    glassEnabled: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    hasSkinDecoration: Boolean = false,
): FloatingBottomBarSelectionColors {
    val nativeNavigationColors = AppInteractionColors.nativeNavigation(AppNavigationColorRole.BAR)
    val useNativeMiuixNavigation = isMiuixNonGlassEnabled() && !hasSkinDecoration
    val themedMiuixSelection = LocalAppUiStyle.current == AppUiStyle.MIUIX && !glassEnabled && !hasSkinDecoration
    val themedMd3Selection = LocalAppUiStyle.current == AppUiStyle.MATERIAL3 && !glassEnabled && !hasSkinDecoration
    val nativeSelectionColors = AppInteractionColors.rememberMaterialNavigationSelection()
    val baseSelectedColor = when {
        useNativeMiuixNavigation -> nativeNavigationColors?.selectedContent
            ?: MiuixTheme.colorScheme.onSurfaceContainer
        themedMd3Selection -> nativeSelectionColors.contentColor
        else -> AppContentColors.selectionAccent(glassEnabled)
    }
    val baseUnselectedColor = if (!glassEnabled && !themedMiuixSelection && iconStyle == SharedFloatingBottomBarIconStyle.MATERIAL) {
        AppContentColors.secondaryText()
    } else {
        AppContentColors.primaryText()
    }
    val indicatorSurface = when {
        themedMiuixSelection -> AppInteractionColors.miuixNavigationBarIndicatorColor()
        themedMd3Selection -> nativeSelectionColors.backgroundColor
        else -> null
    }
    return FloatingBottomBarSelectionColors(
        selectedContent = baseSelectedColor,
        unselectedContent = baseUnselectedColor,
        indicatorSurface = indicatorSurface,
        nativeMiuixNavigation = useNativeMiuixNavigation,
        themedMiuixSelection = themedMiuixSelection,
    )
}

@Composable
fun resolveMaterialBottomBarIcon(item: BottomNavItem, selected: Boolean): ImageVector = when (item) {
    BottomNavItem.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    BottomNavItem.DYNAMIC -> if (selected) Icons.Filled.Notifications else Icons.Outlined.NotificationsNone
    BottomNavItem.STORY -> if (selected) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircleOutline
    BottomNavItem.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
    BottomNavItem.LISTEN_VIDEO -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    BottomNavItem.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    BottomNavItem.FAVORITE -> if (selected) Icons.Filled.CollectionsBookmark else Icons.Outlined.CollectionsBookmark
    BottomNavItem.FAVORITE_SUBSCRIBED -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
    BottomNavItem.SUBSCRIPTIONS -> FeatureDrawableIcons.ms_rss_feed_24
    BottomNavItem.LIVE -> if (selected) BottomBarLiveIconFilled else BottomBarLiveIconOutlined
    BottomNavItem.WATCHLATER -> if (selected) Icons.Filled.WatchLater else Icons.Outlined.WatchLater
    BottomNavItem.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    BottomNavItem.PLUGINS -> if (selected) Icons.Filled.Extension else Icons.Outlined.Extension
}

@Composable
fun resolveHomeNavigationBarIcon(item: BottomNavItem, selected: Boolean): ImageVector =
    resolveMiuixBottomNavigationIcon(item, selected)

@Composable
internal fun resolveSharedBottomBarIcon(
    item: BottomNavItem,
    selected: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
): ImageVector = when (iconStyle) {
    SharedFloatingBottomBarIconStyle.MATERIAL -> resolveMaterialBottomBarIcon(item, selected)
    SharedFloatingBottomBarIconStyle.MIUIX -> resolveHomeNavigationBarIcon(item, selected)
}

@Composable
private fun BottomBarBlendedMiuixIcon(
    item: BottomNavItem,
    unreadCount: Int = 0,
    selectedAlpha: Float,
    contentDescription: String?,
    contentColor: Color,
    floatingCompactBadge: Boolean = false,
) {
    val clampedSelectedAlpha = selectedAlpha.coerceIn(0f, 1f)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        BottomBarReminderBadgeAnchor(item = item, unreadCount = unreadCount, floatingCompact = floatingCompactBadge) {
            val idleIcon = resolveHomeNavigationBarIcon(item, selected = false)
            val activeIcon = resolveHomeNavigationBarIcon(item, selected = true)
            if (idleIcon == activeIcon) {
                AppIcon(imageVector = idleIcon, contentDescription = contentDescription, tint = contentColor)
            } else {
                AppIcon(imageVector = idleIcon, contentDescription = contentDescription, tint = contentColor, modifier = Modifier.alpha(1f - clampedSelectedAlpha))
                AppIcon(imageVector = activeIcon, contentDescription = null, tint = contentColor, modifier = Modifier.alpha(clampedSelectedAlpha))
            }
        }
    }
}

@Composable
private fun BottomBarBlendedMaterialIcon(
    item: BottomNavItem,
    unreadCount: Int = 0,
    selectedAlpha: Float,
    contentDescription: String?,
    contentColor: Color,
    floatingCompactBadge: Boolean = false,
) {
    val clampedSelectedAlpha = selectedAlpha.coerceIn(0f, 1f)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        BottomBarReminderBadgeAnchor(item = item, unreadCount = unreadCount, floatingCompact = floatingCompactBadge) {
            AppIcon(
                imageVector = resolveMaterialBottomBarIcon(item, selected = false),
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.alpha(1f - clampedSelectedAlpha),
            )
            AppIcon(
                imageVector = resolveMaterialBottomBarIcon(item, selected = true),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.alpha(clampedSelectedAlpha),
            )
        }
    }
}

@Composable
fun BottomBarReminderBadgeAnchor(
    item: BottomNavItem?,
    unreadCount: Int = 0,
    modifier: Modifier = Modifier,
    floatingCompact: Boolean = false,
    badgeLift: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    BottomBarReminderBadgeAnchor(
        badgeText = formatBottomBarDynamicReminderBadge(
            if (shouldShowBottomBarDynamicReminderBadge(item, unreadCount)) unreadCount else 0
        ),
        modifier = modifier,
        floatingCompact = floatingCompact,
        badgeLift = badgeLift,
        content = content,
    )
}

@Composable
internal fun BottomBarReminderBadgeAnchor(
    badgeText: String?,
    modifier: Modifier = Modifier,
    floatingCompact: Boolean = false,
    badgeLift: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val badgeSize = if (badgeText == "•") 7.dp else 18.dp
    val badgeTopOverhang = badgeSize / 2f + if (floatingCompact) 0.dp else 1.dp
    val badgeEndOverhang = badgeSize - 1.dp
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (badgeText != null) {
            Box(
                modifier = Modifier.padding(
                    horizontal = badgeEndOverhang / 2,
                    vertical = badgeTopOverhang / 2 + badgeLift.coerceAtLeast(0.dp),
                ),
            ) {
                content()
            }
            BottomBarReminderBadge(badgeText = badgeText, modifier = Modifier.align(Alignment.TopEnd))
        } else {
            content()
        }
    }
}

@Composable
private fun BottomBarReminderBadge(badgeText: String, modifier: Modifier = Modifier) {
    val isDot = badgeText == "•"
    Box(
        modifier = modifier
            .size(if (isDot) 7.dp else 18.dp)
            .background(iOSRed, CircleShape)
            .border(1.dp, AppSurfaceTokens.cardContainer(), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!isDot) {
            AppText(
                text = badgeText,
                tapToCopyEnabled = false,
                color = OpticalContrastPalette.Highlight,
                style = appTabularNumberTextStyle(),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ColumnScope.SharedBottomBarTabVisual(
    item: BottomNavItem?,
    label: String,
    selected: Boolean,
    showIcon: Boolean,
    showText: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    skinIconPath: String?,
    dynamicUnreadCount: Int,
    labelScrimColor: Color,
    labelScrimAlpha: Float,
    hasSkinArtwork: Boolean,
    reminderBadgeText: String?,
    customIcon: ImageVector? = null,
) {
    val localColor = LocalFloatingBottomBarContentColor.current
    val selectedContentColor = LocalFloatingBottomBarSelectedContentColor.current
    val contentColor = when {
        selected && selectedContentColor != Color.Unspecified -> selectedContentColor
        localColor != Color.Unspecified -> localColor
        selected -> AppContentColors.accent()
        else -> AppContentColors.secondaryText()
    }
    val selectedAlpha = if (selected) 1f else 0f
    val selectionScale = LocalFloatingBottomBarItemSelectionScale.current
    val density = LocalDensity.current

    if (showIcon) {
        Box(
            modifier = Modifier.graphicsLayer {
                val scale = selectionScale()
                scaleX = scale
                scaleY = scale
                translationY = with(density) { -resolveNavigationIconSelectionLiftDp(scale).dp.toPx() }
                clip = false
            },
            contentAlignment = Alignment.Center,
        ) {
            if (skinIconPath != null) {
                BottomBarReminderBadgeAnchor(badgeText = reminderBadgeText, floatingCompact = true) {
                    BottomBarSkinIcon(iconPath = skinIconPath, contentDescription = label, selected = selected)
                }
            } else if (customIcon != null) {
                AppIcon(imageVector = customIcon, contentDescription = label, tint = contentColor)
            } else if (item == null) {
                AppIcon(
                    imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                        resolveMiuixPreferredHomeNavigationIcon(tabId = "PARTITION")
                    } else {
                        Icons.AutoMirrored.Outlined.MenuOpen
                    },
                    contentDescription = label,
                    tint = contentColor,
                )
            } else if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                BottomBarBlendedMiuixIcon(
                    item = item,
                    unreadCount = dynamicUnreadCount,
                    selectedAlpha = selectedAlpha,
                    contentDescription = label,
                    contentColor = contentColor,
                    floatingCompactBadge = true,
                )
            } else {
                BottomBarBlendedMaterialIcon(
                    item = item,
                    unreadCount = dynamicUnreadCount,
                    selectedAlpha = selectedAlpha,
                    contentDescription = label,
                    contentColor = contentColor,
                    floatingCompactBadge = true,
                )
            }
        }
    }
    if (showText) {
        AppText(
            text = label,
            color = resolveFloatingBottomBarLabelColor(contentColor, hasSkinArtwork),
            fontSize = resolveFloatingDockLabelFontSize(
                showIcon = showIcon,
                showText = showText,
                fontScale = LocalDensity.current.fontScale,
                typography = MaterialTheme.typography,
            ),
            lineHeight = resolveFloatingDockLabelLineHeight(
                showIcon = showIcon,
                fontScale = LocalDensity.current.fontScale,
                typography = MaterialTheme.typography,
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle).let { baseStyle ->
                val resolvedLabelColor = resolveFloatingBottomBarLabelColor(contentColor, hasSkinArtwork)
                if (hasSkinArtwork) {
                    val haloColor = if (resolvedLabelColor.luminance() > 0.52f) {
                        OpticalContrastPalette.Shadow.copy(alpha = 0.62f)
                    } else {
                        OpticalContrastPalette.Highlight.copy(alpha = 0.78f)
                    }
                    baseStyle.copy(
                        shadow = ComposeTextShadow(
                            color = haloColor,
                            offset = Offset(0f, 0.6f),
                            blurRadius = 2.2f,
                        )
                    )
                } else baseStyle
            },
            modifier = Modifier.bottomBarSkinLabelScrim(
                color = labelScrimColor,
                alpha = if (skinIconPath != null) labelScrimAlpha else 0f,
            ),
        )
    }
}

@Composable
fun BoxScope.BiliPaiMiuixBottomBarIndicatorLayer(
    visible: Boolean,
    dockContentAlpha: Float,
    indicatorTranslationXPx: Float,
    indicatorTranslationYPx: Float = 0f,
    indicatorPanelOffsetPx: Float,
    indicatorPanelOffsetYPx: Float = 0f,
    indicatorWidth: Dp,
    indicatorHeight: Dp = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small,
    shellShape: Shape,
    liquidGlassPreset: BottomBarLiquidGlassPreset,
    contentBackdrop: MiuixBackdrop?,
    backdrop: MiuixBackdrop?,
    indicatorLensSpec: BottomBarBackdropPresetLensSpec,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    effectivePressProgress: Float,
    indicatorIdleSurfaceColor: Color,
    glassEnabled: Boolean,
    indicatorEffectsEnabled: Boolean = glassEnabled,
    motionProgress: Float,
    velocityItemsPerSecond: Float,
    isDragging: Boolean,
    indicatorLayerScaleProgress: Float,
    indicatorLayerScaleTransform: BottomBarIndicatorLayerTransform? = null,
    dragScaleTarget: Float = BOTTOM_BAR_INDICATOR_DRAG_SCALE_TARGET,
    bottomBarMotionSpec: BottomBarMotionSpec,
    isDarkTheme: Boolean,
    swapMotionAxes: Boolean = false,
    opticalShellExtentDp: Float? = null,
    indicatorScaleTransformProvider: (() -> BottomBarIndicatorLayerTransform)? = null,
    indicatorAlignment: Alignment = Alignment.CenterStart,
    interactionModifier: Modifier = Modifier,
    wobblePosition: (() -> Float)? = null,
    wobbleSelection: (() -> Any?)? = null,
    wobbleReady: (() -> Boolean)? = null,
    wobbleLastIndex: Int = -1,
) {
    if (!visible) return
    val opticalProgress = resolveSharedLiquidIndicatorLensProgress(
        pressProgress = effectivePressProgress,
        motionProgress = motionProgress,
        isDragging = isDragging,
    )
    val effectiveIndicatorEffectsEnabled = indicatorEffectsEnabled
    val wobbleEnabled = glassEnabled && effectiveIndicatorEffectsEnabled &&
        LocalLiquidIndicatorWobbleEnabled.current
    val motionExtentPx = with(LocalDensity.current) {
        (if (swapMotionAxes) indicatorHeight else indicatorWidth).toPx().coerceAtLeast(1f)
    }
    val canRecoil: () -> Boolean = {
        !isDragging && (wobbleReady?.invoke() ?: (
            effectivePressProgress <= 0.001f && abs(velocityItemsPerSecond) <= 0.01f &&
                indicatorLayerScaleProgress <= 0.001f &&
                abs((indicatorLayerScaleTransform?.scaleX ?: 1f) - 1f) <= 0.001f &&
                abs((indicatorLayerScaleTransform?.scaleY ?: 1f) - 1f) <= 0.001f
            ))
    }
    val wobble = rememberLiquidIndicatorWobble(
        enabled = wobbleEnabled,
        geometryKey = swapMotionAxes to wobbleLastIndex,
        canSettle = canRecoil,
        selectionKey = { wobbleSelection?.invoke() },
        interactionActive = { isDragging },
    ) {
        wobblePosition?.invoke() ?:
            ((if (swapMotionAxes) indicatorTranslationYPx else indicatorTranslationXPx) / motionExtentPx)
    }
    val rawIndicatorLayerTransform: () -> BottomBarIndicatorLayerTransform = {
        if (effectiveIndicatorEffectsEnabled) {
            resolveBottomBarIndicatorLayerTransform(
                motionProgress = motionProgress,
                velocityItemsPerSecond = velocityItemsPerSecond *
                    if (glassEnabled && !isDragging) wobble.velocityWeight else 1f,
                isDragging = isDragging,
                dragScaleProgress = indicatorLayerScaleProgress,
                dragScaleTransform = indicatorScaleTransformProvider?.invoke() ?: indicatorLayerScaleTransform,
                dragScaleTarget = dragScaleTarget,
                motionSpec = bottomBarMotionSpec,
            )
        } else {
            BottomBarIndicatorLayerTransform(scaleX = 1f, scaleY = 1f)
        }
    }
    val indicatorLayerTransform: () -> BottomBarIndicatorLayerTransform = {
        val rawTransform = rawIndicatorLayerTransform()
        if (swapMotionAxes) {
            BottomBarIndicatorLayerTransform(scaleX = rawTransform.scaleY, scaleY = rawTransform.scaleX)
        } else {
            rawTransform
        }
    }
    val recoilStretch: () -> Float = { resolveLiquidIndicatorRecoilStretch(wobble.value, canRecoil()) }
    val layerScaleX: () -> Float = {
        if (!glassEnabled) indicatorLayerTransform().scaleX
        else if (swapMotionAxes) liquidWobbleScaleY(indicatorLayerTransform().scaleX, recoilStretch())
        else liquidWobbleScaleX(indicatorLayerTransform().scaleX, recoilStretch())
    }
    val layerScaleY: () -> Float = {
        if (!glassEnabled) indicatorLayerTransform().scaleY
        else if (swapMotionAxes) liquidWobbleScaleX(indicatorLayerTransform().scaleY, recoilStretch())
        else liquidWobbleScaleY(indicatorLayerTransform().scaleY, recoilStretch())
    }
    val opticalProgressProvider: () -> Float = {
        if (glassEnabled) maxOf(
            opticalProgress,
            liquidIndicatorShapeProgress(layerScaleX(), layerScaleY(), dragScaleTarget),
        ) else opticalProgress
    }
    val indicatorBackdrop = if (!glassEnabled) {
        null
    } else if (shouldUseBottomBarCombinedIndicatorBackdrop(liquidGlassPreset)) {
        contentBackdrop
    } else {
        backdrop
    }
    val gravityGate = if (glassEnabled) rememberDecorativeAnimationGate() else null
    val latestOpticalProgress = rememberUpdatedState(opticalProgressProvider)
    val highlightActive = if (glassEnabled) {
        remember { derivedStateOf { latestOpticalProgress.value() > 0.001f } }.value
    } else false
    val pillHighlight = if (glassEnabled) {
        rememberBiliPaiGravityHighlight(
            iosIndicatorSpecular,
            extraDegrees = if (swapMotionAxes) 0f else 90f,
            width = resolveDockPillHighlightWidthDp(
                indicatorWidthDp = if (swapMotionAxes) indicatorHeight.value else indicatorWidth.value,
                indicatorHeightDp = if (swapMotionAxes) indicatorWidth.value else indicatorHeight.value,
            ).dp,
            active = indicatorBackdrop != null && dockContentAlpha > 0f &&
                highlightActive && gravityGate?.active == true,
        )
    } else null

    Box(
        modifier = Modifier
            .alpha(dockContentAlpha)
            .graphicsLayer {
                translationX = indicatorTranslationXPx + indicatorPanelOffsetPx
                translationY = indicatorTranslationYPx + indicatorPanelOffsetYPx
                if (glassEnabled && wobbleLastIndex >= 0) {
                    val shift = liquidWobbleEdgeTranslationPx(
                        recoilStretch(),
                        wobblePosition?.invoke() ?: 0f,
                        wobbleLastIndex,
                        if (swapMotionAxes) size.height else size.width,
                        4.dp.toPx(),
                        baseScale = if (swapMotionAxes) indicatorLayerTransform().scaleY else indicatorLayerTransform().scaleX,
                    )
                    if (swapMotionAxes) translationY += shift else translationX += shift
                }
                if (indicatorBackdrop == null && effectiveIndicatorEffectsEnabled) {
                    scaleX = layerScaleX()
                    scaleY = layerScaleY()
                }
            }
            .width(indicatorWidth)
            .height(indicatorHeight)
            .align(indicatorAlignment)
            .zIndex(2f)
            .then(gravityGate?.modifier ?: Modifier)
            .then(interactionModifier)
            .run {
                if (indicatorBackdrop != null) {
                    floatingDockIndicatorOptics(
                        backdrop = indicatorBackdrop,
                        shape = shellShape,
                        thickness = if (swapMotionAxes) indicatorWidth else indicatorHeight,
                        shellExtent = if (swapMotionAxes) {
                            (opticalShellExtentDp ?: (indicatorWidth.value * 64f / 56f)).dp
                        } else (indicatorHeight.value * 64f / 56f).dp,
                        tuning = liquidGlassTuning,
                        darkTheme = isDarkTheme,
                        progressProvider = opticalProgressProvider,
                        scaleXProvider = layerScaleX,
                        scaleYProvider = layerScaleY,
                        vertical = swapMotionAxes,
                        gapOnlyDispersion = !glassEnabled,
                        highlightProvider = { pillHighlight?.value },
                        highlightAlphaProvider = {
                            if (glassEnabled) opticalProgressProvider() else if (isDragging) opticalProgress else 0f
                        },
                        idleColor = indicatorIdleSurfaceColor,
                    )
                } else {
                    this
                }
            },
    )
}

@Composable
fun BiliPaiBottomBarSearchVisualContent(
    expanded: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    contentColor: Color,
    accentColor: Color,
    iconScale: () -> Float,
    fieldAlpha: () -> Float,
    interactive: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    glassSearchVisuals: Boolean = false,
    pendingUserImeRequest: Boolean = false,
    onUserImeRequestConsumed: () -> Unit = {},
) {
    val searchHaptic = rememberHapticFeedback(AppHapticScene.NAVIGATION)
    val submitWithFeedback: () -> Unit = {
        searchHaptic(HapticType.LIGHT)
        onSubmit()
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentOnUserImeRequestConsumed by rememberUpdatedState(onUserImeRequestConsumed)
    LaunchedEffect(pendingUserImeRequest, expanded, interactive) {
        if (!shouldRequestBottomBarSearchIme(pendingUserImeRequest)) return@LaunchedEffect
        if (expanded && interactive) {
            runCatching { focusRequester.requestFocus() }
            currentOnUserImeRequestConsumed()
        }
    }
    LaunchedEffect(expanded) {
        if (!expanded) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    val latestFieldAlpha by rememberUpdatedState(fieldAlpha)
    val showFieldContent by remember(expanded) {
        derivedStateOf { expanded || latestFieldAlpha() > 0f }
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .bottomBarSearchContentInsets(
                progress = fieldAlpha,
                expandedInset = if (glassSearchVisuals) 16.dp else AppSpacingTokens.Large,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .size(AppChromeSizeTokens.MinimumTouchTarget)
                .appSearchElasticPress(enabled = expanded && interactive)
                .then(
                    if (expanded && interactive) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = submitWithFeedback,
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                    rememberAppSearchIcon()
                } else {
                    Icons.Outlined.Search
                },
                contentDescription = "搜索",
                tint = contentColor,
                modifier = Modifier
                    .size(AppSpacingTokens.ExtraLarge)
                    .graphicsLayer {
                        val glyphScale = resolveAppSearchGlyphOpticalScale(
                            if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                                AppSemanticIconFamily.MIUIX
                            } else {
                                AppSemanticIconFamily.MATERIAL
                            }
                        )
                        val scale = iconScale() * glyphScale
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
        if (showFieldContent) {
            Spacer(modifier = Modifier.width(if (glassSearchVisuals) 4.dp else AppSpacingTokens.Small + AppSpacingTokens.Micro))
            if (interactive) {
                ProvideAppHapticScene(AppHapticScene.TEXT) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitWithFeedback() }),
                        modifier = Modifier
                            .focusRequester(focusRequester)
                            .weight(1f)
                            .graphicsLayer { alpha = fieldAlpha() },
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isBlank()) {
                                    AppText(
                                        text = "搜索",
                                        color = contentColor.copy(alpha = 0.45f),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = fieldAlpha() },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    AppText(
                        text = query.ifBlank { "搜索" },
                        color = if (query.isBlank()) contentColor.copy(alpha = 0.45f) else contentColor,
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

fun resolveBottomBarSurfaceColor(
    surfaceColor: Color,
    blurEnabled: Boolean,
    blurIntensity: BlurIntensity,
): Color {
    val alpha = if (blurEnabled) BlurStyles.getBackgroundAlpha(blurIntensity) else return surfaceColor
    return surfaceColor.copy(alpha = alpha)
}

fun shouldUseHomeCombinedClickable(item: BottomNavItem, isSelected: Boolean): Boolean =
    item == BottomNavItem.HOME && isSelected

enum class BottomBarPrimaryTapAction {
    Navigate,
    HomeReselect,
}

fun resolveBottomBarPrimaryTapAction(item: BottomNavItem, isSelected: Boolean): BottomBarPrimaryTapAction =
    if (item == BottomNavItem.HOME && isSelected) BottomBarPrimaryTapAction.HomeReselect
    else BottomBarPrimaryTapAction.Navigate

fun performBottomBarPrimaryTap(
    item: BottomNavItem,
    isSelected: Boolean,
    haptic: (HapticType) -> Unit,
    onNavigate: () -> Unit,
    onHomeReselect: () -> Unit,
) {
    haptic(HapticType.LIGHT)
    when (resolveBottomBarPrimaryTapAction(item, isSelected)) {
        BottomBarPrimaryTapAction.Navigate -> onNavigate()
        BottomBarPrimaryTapAction.HomeReselect -> onHomeReselect()
    }
}

fun performMaterialBottomBarTap(haptic: (HapticType) -> Unit, onClick: () -> Unit) {
    haptic(HapticType.LIGHT)
    onClick()
}

fun shouldAcceptBottomBarTap(
    tappedItem: BottomNavItem,
    lastTappedItem: BottomNavItem?,
    currentTimeMillis: Long,
    lastTapTimeMillis: Long,
    debounceWindowMillis: Long,
): Boolean {
    if (lastTappedItem == null || tappedItem != lastTappedItem) return true
    return currentTimeMillis - lastTapTimeMillis > debounceWindowMillis
}

fun shouldUseBottomReselectCombinedClickable(item: BottomNavItem, isSelected: Boolean): Boolean =
    isSelected && item == BottomNavItem.DYNAMIC

data class BottomBarItemColorBinding(
    val colorIndex: Int,
    val hasCustomAccent: Boolean,
)

fun resolveBottomBarItemColorBinding(
    item: BottomNavItem,
    itemColorIndices: Map<String, Int>,
): BottomBarItemColorBinding {
    if (itemColorIndices.isEmpty()) return BottomBarItemColorBinding(0, false)
    val match = resolveBottomNavItemLookupKeys(item).firstNotNullOfOrNull { key -> itemColorIndices[key] }
    return if (match != null) BottomBarItemColorBinding(match, true) else BottomBarItemColorBinding(0, false)
}

fun resolveBottomBarSelectedContentColor(
    item: BottomNavItem,
    binding: BottomBarItemColorBinding,
    themeColor: Color,
): Color = if (binding.hasCustomAccent) BottomBarColors.getColorByIndex(binding.colorIndex) else themeColor

fun resolveAndroidNativeBottomBarItemContentColor(
    contentColorOverride: Color?,
    animatedContentColor: Color,
): Color = contentColorOverride ?: animatedContentColor

fun resolveBottomBarSlidingContentColor(
    unselectedColor: Color,
    selectedColor: Color,
    selectionFraction: Float,
    isPending: Boolean,
): Color {
    val fraction = selectionFraction.coerceIn(0f, 1f)
    if (isPending) return selectedColor
    return lerpColor(start = unselectedColor, stop = selectedColor, fraction = fraction)
}

fun resolveBottomBarReadableContentColor(
    isLightMode: Boolean,
    liquidGlassProgress: Float,
    contentLuminance: Float,
): Color {
    if (isLightMode) return OpticalContrastPalette.Shadow
    val shouldUseDarkForeground = liquidGlassProgress >= 0.62f && contentLuminance > 0.6f
    return if (shouldUseDarkForeground) {
        OpticalContrastPalette.Shadow.copy(alpha = 0.82f)
    } else {
        OpticalContrastPalette.Highlight.copy(alpha = if (liquidGlassProgress < 0.35f) 0.97f else 0.95f)
    }
}

fun resolveIos26BottomIndicatorGrayColor(isDarkTheme: Boolean): Color =
    if (isDarkTheme) iOSSystemGray3 else iOSSystemGray
