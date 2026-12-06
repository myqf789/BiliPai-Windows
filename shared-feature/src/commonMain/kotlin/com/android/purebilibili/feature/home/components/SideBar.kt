package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.focusGroup
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.AppSpacingTokens

import com.android.purebilibili.core.platform.monotonicElapsedMs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppPlatformNavigationRail
import com.android.purebilibili.core.ui.components.AppPlatformNavigationRailItem
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import coil3.compose.AsyncImage
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.theme.ThemeAtmosphereSpec
import com.android.purebilibili.core.theme.rememberThemeAtmosphereSpec
import com.android.purebilibili.feature.home.localFileImageModel
import com.android.purebilibili.feature.common.featureString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.rememberAppNavigationCapabilities
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.shouldUseExpandedNavigationRailForLayout
import com.android.purebilibili.core.util.rememberHapticFeedback
import dev.chrisbanes.haze.HazeState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewSidebar

/**
 * 平板端侧边导航栏 - 垂直版本的 FrostedBottomBar
 */
internal fun performHomeSideBarItemTap(
    haptic: (HapticType) -> Unit,
    onClick: () -> Unit
) {
    haptic(HapticType.LIGHT)
    onClick()
}

internal data class SideBarSkinVisuals(
    val backgroundImagePath: String? = null,
    val bottomTrimImagePath: String? = null,
    val tintColor: Color = Color.Unspecified,
    val selectedAccentColor: Color = Color.Unspecified,
    val hasSkinOverlay: Boolean = false,
)

internal fun resolveSideBarSkinVisuals(
    bottomBarDecoration: BottomBarUiSkinDecoration?,
    homeDecoration: HomeUiSkinDecoration?,
): SideBarSkinVisuals {
    val backgroundImagePath = homeDecoration?.sideBackgroundImagePath
    val bottomTrimImagePath = homeDecoration?.sideBottomTrimImagePath
        ?: bottomBarDecoration?.bottomTrimImagePath
    val tintColor = listOfNotNull(
        homeDecoration?.sideBackgroundTint?.takeIf { it != Color.Transparent && it != Color.Unspecified },
        bottomBarDecoration?.liquidGlassSurfaceTint?.takeIf { it != Color.Unspecified },
        bottomBarDecoration?.bottomTrimTint?.takeIf { it != Color.Unspecified },
        homeDecoration?.topAtmosphereTint?.takeIf { it != Color.Unspecified },
    ).firstOrNull() ?: Color.Unspecified
    val selectedAccentColor = listOfNotNull(
        bottomBarDecoration?.bottomSelectedTint?.takeIf { it != Color.Unspecified },
        bottomBarDecoration?.bottomTrimAccent?.takeIf { it != Color.Unspecified },
        homeDecoration?.topAtmosphereTint?.takeIf { it != Color.Unspecified },
    ).firstOrNull() ?: Color.Unspecified
    val hasSkinOverlay = !backgroundImagePath.isNullOrBlank() ||
        !bottomTrimImagePath.isNullOrBlank() ||
        tintColor != Color.Unspecified
    return SideBarSkinVisuals(
        backgroundImagePath = backgroundImagePath,
        bottomTrimImagePath = bottomTrimImagePath,
        tintColor = tintColor,
        selectedAccentColor = selectedAccentColor,
        hasSkinOverlay = hasSkinOverlay,
    )
}

private val SideBarBottomTrimTopFeatherBrush = Brush.verticalGradient(
    0.00f to Color.Transparent,
    0.35f to Color.Black.copy(alpha = 0.55f),
    0.72f to Color.Black,
    1.00f to Color.Black,
)

@Composable
private fun BoxScope.SideBarSkinAtmosphereLayer(
    visuals: SideBarSkinVisuals,
    atmosphereSpec: ThemeAtmosphereSpec,
    isDark: Boolean,
) {
    val ambientWashColor = if (visuals.tintColor != Color.Unspecified) {
        visuals.tintColor
    } else {
        atmosphereSpec.primaryGlow
    }
    val topAlpha = if (visuals.tintColor != Color.Unspecified) {
        if (isDark) 0.16f else 0.14f
    } else {
        if (isDark) 0.10f else 0.07f
    }
    val bottomAlpha = if (visuals.tintColor != Color.Unspecified) {
        if (isDark) 0.22f else 0.18f
    } else {
        if (isDark) 0.12f else 0.08f
    }
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ambientWashColor.copy(alpha = topAlpha),
                        Color.Transparent,
                        ambientWashColor.copy(alpha = bottomAlpha),
                    )
                )
            )
            .clearAndSetSemantics {},
    )
    visuals.backgroundImagePath?.takeIf { it.isNotBlank() }?.let { bgPath ->
        AsyncImage(
            model = localFileImageModel(bgPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (isDark) 0.18f else 0.22f,
            modifier = Modifier
                .matchParentSize()
                .clearAndSetSemantics {},
        )
    }
    visuals.bottomTrimImagePath?.takeIf { it.isNotBlank() }?.let { trimPath ->
        AsyncImage(
            model = localFileImageModel(trimPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.BottomCenter,
            alpha = if (isDark) 0.34f else 0.44f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = AppSpacingTokens.TripleExtraLarge * 2)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = SideBarBottomTrimTopFeatherBrush,
                        blendMode = BlendMode.DstIn,
                    )
                }
                .clearAndSetSemantics {},
        )
    }
}

@Composable
fun FrostedSideBar(
    currentItem: BottomNavItem = BottomNavItem.HOME,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    firstItemModifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onHomeDoubleTap: () -> Unit = {},
    onDynamicDoubleTap: () -> Unit = {},
    visibleItems: List<BottomNavItem> = listOf(
        BottomNavItem.HOME,
        BottomNavItem.DYNAMIC,
        BottomNavItem.HISTORY,
        BottomNavItem.PROFILE
    ),
    itemColorIndices: Map<String, Int> = emptyMap(),
    itemLabels: Map<String, String> = emptyMap(),
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    sidebarExpanded: Boolean = true,
    onSidebarExpandedChange: (Boolean) -> Unit = {},
    onToggleSidebar: (() -> Unit)? = null,
    onAccountSwitchClick: (() -> Unit)? = null,
) {
    val foldPosture = LocalAppWindowAdaptiveInfo.current.posture
    if (foldPosture == AppFoldPosture.Tabletop) {
        return
    }
    val uiSkinState = LocalUiSkinState.current
    val homeSkinDecoration = rememberHomeUiSkinDecoration(uiSkinState)
    val skinVisuals = remember(uiSkinDecoration, homeSkinDecoration) {
        resolveSideBarSkinVisuals(uiSkinDecoration, homeSkinDecoration)
    }
    val atmosphereSpec = rememberThemeAtmosphereSpec()
    val groupedModifier = modifier.focusGroup()
    ProvideBottomBarSkinMotion(uiSkinDecoration) {
        if (rememberAppNavigationCapabilities().usePlatformSideRail) {
            MiuixSideBar(
                currentItem = currentItem,
                onItemClick = onItemClick,
                modifier = groupedModifier,
                firstItemModifier = firstItemModifier,
                hazeState = hazeState,
                onHomeDoubleTap = onHomeDoubleTap,
                onDynamicDoubleTap = onDynamicDoubleTap,
                visibleItems = visibleItems,
                itemLabels = itemLabels,
                uiSkinDecoration = uiSkinDecoration,
                skinVisuals = skinVisuals,
                atmosphereSpec = atmosphereSpec,
                sidebarExpanded = sidebarExpanded,
                onSidebarExpandedChange = onSidebarExpandedChange,
                onToggleSidebar = onToggleSidebar,
                onAccountSwitchClick = onAccountSwitchClick,
            )
        } else if (
            com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 &&
            !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
            uiSkinDecoration == null && !skinVisuals.hasSkinOverlay && itemColorIndices.isEmpty()
        ) {
            MaterialSideBar(
                currentItem = currentItem,
                onItemClick = onItemClick,
                visibleItems = visibleItems,
                itemLabels = itemLabels,
                expanded = sidebarExpanded,
                onExpandedChange = onSidebarExpandedChange,
                onHomeDoubleTap = onHomeDoubleTap,
                onDynamicDoubleTap = onDynamicDoubleTap,
                onToggleSidebar = onToggleSidebar,
                onAccountSwitchClick = onAccountSwitchClick,
                firstItemModifier = firstItemModifier,
                modifier = groupedModifier,
            )
        } else {
            FrostedSideBarContent(
                currentItem = currentItem,
                onItemClick = onItemClick,
                modifier = groupedModifier,
                firstItemModifier = firstItemModifier,
                hazeState = hazeState,
                onHomeDoubleTap = onHomeDoubleTap,
                onDynamicDoubleTap = onDynamicDoubleTap,
                visibleItems = visibleItems,
                itemLabels = itemLabels,
                uiSkinDecoration = uiSkinDecoration,
                skinVisuals = skinVisuals,
                atmosphereSpec = atmosphereSpec,
                sidebarExpanded = sidebarExpanded,
                onSidebarExpandedChange = onSidebarExpandedChange,
                onToggleSidebar = onToggleSidebar,
                onAccountSwitchClick = onAccountSwitchClick,
            )
        }
    }
}

@Composable
private fun MiuixSideBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier,
    firstItemModifier: Modifier,
    hazeState: HazeState?,
    onHomeDoubleTap: () -> Unit,
    onDynamicDoubleTap: () -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    skinVisuals: SideBarSkinVisuals,
    atmosphereSpec: ThemeAtmosphereSpec,
    sidebarExpanded: Boolean,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onToggleSidebar: (() -> Unit)?,
    onAccountSwitchClick: (() -> Unit)?,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val expandable = shouldUseExpandableMiuixSideBar(
        shouldUseExpandedNavigationRailForLayout(
            windowSizeClass = LocalWindowSizeClass.current,
            foldPosture = LocalAppWindowAdaptiveInfo.current.posture,
        ),
    )
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val chromeBackground = AppSurfaceTokens.surface()
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val blurIntensity = com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity()
    val backgroundAlpha = com.android.purebilibili.core.ui.blur.BlurStyles.getBackgroundAlpha(blurIntensity)
    val railBaseColor = if (hazeState != null) {
        val rawColor = chromeBackground.copy(alpha = backgroundAlpha)
        if (globalWallpaperVisible) {
            val protectiveColor = resolveGlobalWallpaperProtectiveColor(
                baseColor = chromeBackground,
                lightAlpha = 0.70f,
                darkAlpha = 0.76f
            )
            rawColor.copy(alpha = maxOf(rawColor.alpha, protectiveColor.alpha))
        } else {
            rawColor
        }
    } else {
        chromeBackground
    }
    val railColor = if (skinVisuals.hasSkinOverlay) {
        railBaseColor.copy(alpha = minOf(railBaseColor.alpha, 0.76f))
    } else {
        railBaseColor.copy(alpha = minOf(railBaseColor.alpha, 0.92f))
    }
    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (hazeState != null) {
                    Modifier.unifiedBlur(hazeState, shape = androidx.compose.ui.graphics.RectangleShape)
                } else {
                    Modifier.background(chromeBackground)
                }
            ),
    ) {
        SideBarSkinAtmosphereLayer(
            visuals = skinVisuals,
            atmosphereSpec = atmosphereSpec,
            isDark = isDark,
        )
        AppPlatformNavigationRail(
            expanded = expandable,
            initiallyExpanded = sidebarExpanded,
            onExpandedChange = onSidebarExpandedChange,
            modifier = Modifier.fillMaxHeight(),
            color = railColor,
            showDivider = true,
        ) {
        visibleItems.forEachIndexed { itemIndex, item ->
            val isSelected = item == currentItem
            val itemLabel = resolveBottomNavItemLabel(item, itemLabels)
            val skinIconPath = uiSkinDecoration?.iconPathFor(
                item = item,
                selected = isSelected,
                visibleItems = visibleItems,
            )
            val itemModifier = if (itemIndex == 0) firstItemModifier else Modifier
            val selectionTransform = rememberNavigationSelectionTransform(
                selected = isSelected,
                label = "${item.name}_miuix_side_bar",
            )
            val animatedItemModifier = itemModifier.graphicsLayer {
                scaleX = selectionTransform.scale()
                scaleY = selectionTransform.scale()
                rotationZ = selectionTransform.rotationDegrees()
            }
            val onItemTap = {
                val nowMs = monotonicElapsedMs()
                val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
                    item = item,
                    nowMs = nowMs,
                    lastDynamicClickMs = lastDynamicClickMs
                )
                if (isDynamicDoubleTap) {
                    lastDynamicClickMs = 0L
                    haptic(HapticType.MEDIUM)
                    onDynamicDoubleTap()
                } else {
                    when (
                        resolveHomeSideBarClickAction(
                            item = item,
                            nowMs = nowMs,
                            lastHomeClickMs = lastHomeClickMs
                        )
                    ) {
                        HomeSideBarClickAction.HOME_DOUBLE_TAP -> {
                            lastHomeClickMs = 0L
                            haptic(HapticType.MEDIUM)
                            onHomeDoubleTap()
                        }
                        HomeSideBarClickAction.NAVIGATE -> {
                            if (item == BottomNavItem.HOME) {
                                lastHomeClickMs = nowMs
                            }
                            if (item == BottomNavItem.DYNAMIC) {
                                lastDynamicClickMs = nowMs
                            }
                            performHomeSideBarItemTap(
                                haptic = haptic,
                                onClick = { onItemClick(item) }
                            )
                        }
                    }
                }
            }

            if (shouldUseMiuixOfficialSideBarItem(skinIconPath)) {
                AppPlatformNavigationRailItem(
                    selected = isSelected,
                    onClick = onItemTap,
                    icon = resolveHomeNavigationBarIcon(item, isSelected),
                    label = itemLabel,
                    modifier = animatedItemModifier
                )
            } else {
                MiuixSideBarSkinItem(
                    selected = isSelected,
                    label = itemLabel,
                    skinIconPath = skinIconPath,
                    onClick = onItemTap,
                    modifier = animatedItemModifier
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        if (onAccountSwitchClick != null) {
            AppPlatformNavigationRailItem(
                selected = false,
                onClick = { haptic(HapticType.LIGHT); onAccountSwitchClick() },
                icon = Icons.Outlined.SwapHoriz,
                label = "切换账号",
            )
        }
        if (onToggleSidebar != null) {
            AppPlatformNavigationRailItem(
                selected = false,
                onClick = { haptic(HapticType.LIGHT); onToggleSidebar() },
                icon = Icons.Outlined.ViewSidebar,
                label = "切换到底栏",
            )
        }
        }
    }
}

@Composable
private fun ColumnScope.MiuixSideBarSkinItem(
    selected: Boolean,
    label: String,
    skinIconPath: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = AppContentColors.accent()
    val unselectedColor = AppSurfaceTokens.onSurface().copy(alpha = 0.6f)
    val iconColor = if (selected) primaryColor else unselectedColor
    Column(
        modifier = modifier
            .padding(vertical = AppSpacingTokens.Medium)
            .size(AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides iconColor) {
            if (skinIconPath != null) {
                BottomBarSkinIcon(
                    iconPath = skinIconPath,
                    contentDescription = label,
                    selected = selected,
                    size = resolveBottomBarMiuixSkinDockIconSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = MaterialTheme.typography.labelSmall.fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = iconColor
        )
    }
}

@Composable
private fun FrostedSideBarBlendedMaterialIcon(
    item: BottomNavItem,
    selected: Boolean,
    contentDescription: String?,
    contentColor: Color,
) {
    val selectedAlpha = if (selected) 1f else 0f
    Box {
        AppIcon(
            imageVector = resolveMaterialBottomBarIcon(item, selected = false),
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.alpha(1f - selectedAlpha),
        )
        AppIcon(
            imageVector = resolveMaterialBottomBarIcon(item, selected = true),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.alpha(selectedAlpha),
        )
    }
}

@Composable
private fun FrostedSideBarContent(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier,
    firstItemModifier: Modifier,
    hazeState: HazeState?,
    onHomeDoubleTap: () -> Unit,
    onDynamicDoubleTap: () -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    skinVisuals: SideBarSkinVisuals,
    atmosphereSpec: ThemeAtmosphereSpec,
    sidebarExpanded: Boolean,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onToggleSidebar: (() -> Unit)?,
    onAccountSwitchClick: (() -> Unit)?,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }
    val canExpand = shouldUseExpandedNavigationRailForLayout(
        windowSizeClass = LocalWindowSizeClass.current,
        foldPosture = LocalAppWindowAdaptiveInfo.current.posture,
    )
    val isExpanded = canExpand && sidebarExpanded
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val blurIntensity = com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity()
    val backgroundAlpha = com.android.purebilibili.core.ui.blur.BlurStyles.getBackgroundAlpha(blurIntensity)
    val chromeBackground = AppSurfaceTokens.chromeBackground()
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val baseContainerColor = if (hazeState != null) {
        val rawColor = chromeBackground.copy(alpha = backgroundAlpha)
        if (globalWallpaperVisible) {
            val protectiveColor = resolveGlobalWallpaperProtectiveColor(
                baseColor = chromeBackground,
                lightAlpha = 0.70f,
                darkAlpha = 0.76f
            )
            rawColor.copy(alpha = maxOf(rawColor.alpha, protectiveColor.alpha))
        } else {
            rawColor
        }
    } else {
        chromeBackground.copy(alpha = 0.95f)
    }
    val sideBarContainerColor = if (skinVisuals.tintColor != Color.Unspecified) {
        lerp(baseContainerColor, skinVisuals.tintColor.copy(alpha = baseContainerColor.alpha), 0.14f)
    } else {
        baseContainerColor
    }

    val collapsedWidth = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge
    val sideBarWidth by animateDpAsState(
        targetValue = if (isExpanded) 196.dp else collapsedWidth,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "frostedSideBarWidth",
    )

    AppSurface(
        modifier = modifier
            .width(sideBarWidth)
            .fillMaxHeight()
            .then(
                if (hazeState != null) {
                    Modifier.unifiedBlur(hazeState, shape = androidx.compose.ui.graphics.RectangleShape)
                } else {
                    Modifier.background(chromeBackground)
                }
            ),
        shape = androidx.compose.ui.graphics.RectangleShape,
        color = sideBarContainerColor,
        border = if (hazeState != null) {
            androidx.compose.foundation.BorderStroke(
                width = AppSpacingTokens.Micro / 4,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AppContentColors.primaryText().copy(alpha = 0.1f)
                    )
                )
            )
        } else {
            androidx.compose.foundation.BorderStroke(
                width = AppSpacingTokens.Micro / 4,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        SideBarSkinAtmosphereLayer(
            visuals = skinVisuals,
            atmosphereSpec = atmosphereSpec,
            isDark = isDark,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                .padding(vertical = AppSpacingTokens.Large),
            horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            if (canExpand) {
                Box(
                    modifier = Modifier
                        .padding(
                            start = if (isExpanded) 14.dp else 0.dp,
                            bottom = AppSpacingTokens.Medium,
                        )
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .clickable {
                            haptic(HapticType.LIGHT)
                            onSidebarExpandedChange(!sidebarExpanded)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.ViewSidebar,
                        contentDescription = if (isExpanded) "收起侧边栏" else "展开侧边栏",
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isExpanded) 6.dp else AppSpacingTokens.Medium),
            ) {
            visibleItems.forEachIndexed { itemIndex, item ->
                val isSelected = item == currentItem
                val itemLabel = resolveBottomNavItemLabel(item, itemLabels)

                val primaryColor = skinVisuals.selectedAccentColor.takeIf { it != Color.Unspecified }
                    ?: AppContentColors.accent()
                val unselectedColor = AppContentColors.primaryText().copy(alpha = 0.65f)
                val skinIconPath = uiSkinDecoration?.iconPathFor(
                    item = item,
                    selected = isSelected,
                    visibleItems = visibleItems,
                )
                val selectionTransform = rememberNavigationSelectionTransform(
                    selected = isSelected,
                    label = "${item.name}_md3_side_bar",
                )

                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) primaryColor else unselectedColor,
                    animationSpec = AppMotionTokens.standardSpec(),
                    label = "iconColor"
                )
                val itemBgColor by animateColorAsState(
                    targetValue = if (isSelected) primaryColor.copy(alpha = 0.13f) else Color.Transparent,
                    animationSpec = AppMotionTokens.standardSpec(),
                    label = "frostedSideBarItemBg"
                )
                val triggerItemClick = {
                    val nowMs = monotonicElapsedMs()
                    val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
                        item = item,
                        nowMs = nowMs,
                        lastDynamicClickMs = lastDynamicClickMs
                    )
                    if (isDynamicDoubleTap) {
                        lastDynamicClickMs = 0L
                        haptic(HapticType.MEDIUM)
                        onDynamicDoubleTap()
                    } else {
                        when (
                            resolveHomeSideBarClickAction(
                                item = item,
                                nowMs = nowMs,
                                lastHomeClickMs = lastHomeClickMs,
                            )
                        ) {
                            HomeSideBarClickAction.HOME_DOUBLE_TAP -> {
                                lastHomeClickMs = 0L
                                haptic(HapticType.MEDIUM)
                                onHomeDoubleTap()
                            }
                            HomeSideBarClickAction.NAVIGATE -> {
                                if (item == BottomNavItem.HOME) {
                                    lastHomeClickMs = nowMs
                                }
                                if (item == BottomNavItem.DYNAMIC) {
                                    lastDynamicClickMs = nowMs
                                }
                                performHomeSideBarItemTap(
                                    haptic = haptic,
                                    onClick = { onItemClick(item) }
                                )
                            }
                        }
                    }
                }

                val itemShape = AppShapes.container(ContainerLevel.Card)
                val iconSlot: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = selectionTransform.scale()
                            scaleY = selectionTransform.scale()
                            rotationZ = selectionTransform.rotationDegrees()
                        }
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconColor) {
                            if (skinIconPath != null) {
                                BottomBarSkinIcon(
                                    iconPath = skinIconPath,
                                    contentDescription = itemLabel,
                                    selected = isSelected,
                                    size = resolveBottomBarMiuixSkinDockIconSize()
                                )
                            } else {
                                FrostedSideBarBlendedMaterialIcon(
                                    item = item,
                                    selected = isSelected,
                                    contentDescription = itemLabel,
                                    contentColor = iconColor,
                                )
                            }
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .heightIn(min = 48.dp)
                            .clip(itemShape)
                            .background(itemBgColor)
                            .then(if (itemIndex == 0) firstItemModifier else Modifier)
                            .clickable(onClick = triggerItemClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        iconSlot()
                        AppText(
                            text = itemLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = iconColor,
                            maxLines = 1,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .heightIn(min = 56.dp)
                            .clip(itemShape)
                            .background(itemBgColor)
                            .then(if (itemIndex == 0) firstItemModifier else Modifier)
                            .clickable(onClick = triggerItemClick)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        iconSlot()
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = itemLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = iconColor,
                            maxLines = 1,
                        )
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

            if (onAccountSwitchClick != null) {
                SideBarAccountSwitchButton(
                    onClick = onAccountSwitchClick,
                    tint = AppContentColors.secondaryText().copy(alpha = 0.78f),
                    modifier = if (isExpanded) Modifier.padding(start = 14.dp) else Modifier,
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            }

            if (onToggleSidebar != null) {
                val sidebarLabel = featureString("sidebar_toggle", "侧边栏")
                Box(
                    modifier = Modifier
                        .then(if (isExpanded) Modifier.padding(start = 14.dp) else Modifier)
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .clickable {
                            haptic(HapticType.LIGHT)
                            onToggleSidebar()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        Icons.Outlined.ViewSidebar,
                        contentDescription = sidebarLabel,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.78f),
                        modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun SideBarAccountSwitchButton(
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    Box(
        modifier = modifier
            .size(AppChromeSizeTokens.MinimumTouchTarget)
            .clip(AppShapes.container(ContainerLevel.Card))
            .clickable {
                haptic(HapticType.LIGHT)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            Icons.Outlined.SwapHoriz,
            contentDescription = "切换账号",
            tint = tint,
            modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
        )
    }
}
