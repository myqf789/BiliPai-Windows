package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import coil3.compose.AsyncImage
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.theme.ThemeAtmosphereBackdrop
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.LocalMainHazeState
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.performance.ProvideRuntimeVisualGuard
import com.android.purebilibili.core.ui.resolveLiquidGlassIndicatorHorizontalInsetDp
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperUri
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.desktop.PortableStorageConfig
import com.android.purebilibili.desktop.Win10RuntimePolicy
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.feature.home.HomeWallpaperBackdrop
import com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.FloatingBottomBar
import com.android.purebilibili.feature.home.components.FloatingBottomBarColors
import com.android.purebilibili.feature.home.components.FloatingBottomBarItem
import com.android.purebilibili.feature.home.components.FloatingBottomBarMode
import com.android.purebilibili.feature.home.components.FrostedSideBar
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.SharedBottomBarTabVisual
import com.android.purebilibili.feature.home.components.SharedFloatingBottomBarIconStyle
import com.android.purebilibili.feature.home.components.rememberBottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.rememberFloatingBottomBarSelectionColors
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarDockHeight
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarIndicatorHeight
import com.android.purebilibili.feature.home.components.resolveBiliPaiFloatingBottomBarWidth
import com.android.purebilibili.feature.home.components.resolveBottomBarSurfaceColor
import com.android.purebilibili.feature.home.components.resolveBottomNavItemLabel
import com.android.purebilibili.feature.home.components.resolveHomeNavigationBarIcon
import com.android.purebilibili.feature.home.components.shouldShowBottomBarIcon
import com.android.purebilibili.feature.home.components.shouldShowBottomBarText
import com.android.purebilibili.feature.home.localFileImageModel
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance
import com.android.purebilibili.navigation.resolveVisibleBottomBarItems
import com.android.purebilibili.navigation3.BiliPaiNavBackStackController
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.DesktopNav3BackDispatcher
import com.android.purebilibili.navigation3.DesktopNavigationInputHost
import com.android.purebilibili.navigation3.resolveInitialBiliPaiBackStack
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import java.awt.Window

@Composable
fun DesktopShellScreen(
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
    appThemeConfig: AppThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
    homeSettings: HomeSettings = SettingsManager.getInitialHomeSettings(),
    @Suppress("UNUSED_PARAMETER") runtimePolicy: Win10RuntimePolicy,
    @Suppress("UNUSED_PARAMETER") storageConfig: PortableStorageConfig,
    window: Window?,
    windowState: WindowState,
    pipActive: Boolean,
    onTogglePiP: () -> Unit,
    onMinimizeToTray: () -> Unit,
    onMinimizeWindow: () -> Unit,
    onToggleMaximize: () -> Unit,
    onSnapLeft: () -> Unit,
    onSnapRight: () -> Unit,
    onRequestFullscreenToggle: (Boolean) -> Unit,
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val platformContext = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val playerState by controller.uiState.collectAsState()
    val powerState by powerController.state.collectAsState()
    val appNavigationSettings by remember(platformContext) {
        SettingsManager.getAppNavigationSettings(platformContext)
    }.collectAsState(initial = remember { SettingsManager.getInitialAppNavigationSettings() })

    var navController by remember {
        mutableStateOf(
            BiliPaiNavBackStackController(
                backStack = resolveInitialBiliPaiBackStack(),
            )
        )
    }
    var narrowPaneTab by remember { mutableStateOf(DesktopNarrowPaneTab.VIDEO) }
    var dualPaneSideTab by remember { mutableStateOf(DesktopDualPaneSideTab.COMMENTS) }

    val currentKey = navController.currentKey
    val activeDestination = remember(currentKey) {
        DesktopAdaptiveLayoutPolicy.destinationForNavKey(currentKey)
    }
    val visibleSidebarItems = remember(appNavigationSettings.orderedVisibleTabIds) {
        resolveVisibleBottomBarItems(appNavigationSettings.orderedVisibleTabIds)
    }
    val activeSidebarItem = remember(currentKey, visibleSidebarItems) {
        DesktopAdaptiveLayoutPolicy.sidebarItemForNavKey(currentKey, visibleSidebarItems)
    }
    val navigationLayoutMode = remember(appNavigationSettings, homeSettings) {
        DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(appNavigationSettings, homeSettings)
    }
    val uiSkinState = LocalUiSkinState.current
    val bottomBarUiSkinDecoration = rememberBottomBarUiSkinDecoration(uiSkinState)
    val mainHazeState = LocalMainHazeState.current

    // Keep power controller synchronized with video playback state (only active video decode, not listen mode).
    val isVideoActivelyPlaying = playerState.engineState.playing && !playerState.listenMode && !pipActive
    LaunchedEffect(isVideoActivelyPlaying) {
        powerController.setVideoPlaying(isVideoActivelyPlaying)
    }

    val navigateBack: () -> Boolean = remember(navController, playerState.isFullscreen, activeDestination) {
        {
            if (playerState.isFullscreen) {
                controller.setFullscreen(false)
                onRequestFullscreenToggle(false)
                true
            } else {
                val (nextNav, result) = DesktopNav3BackDispatcher.dispatchBack(
                    controller = navController,
                    isOnHomeTab = activeDestination == DesktopNavDestination.HOME,
                    onReturnToHomeTab = {
                        navController = BiliPaiNavBackStackController(listOf(BiliPaiNavKey.MainHost))
                    },
                )
                navController = nextNav
                result.consumed
            }
        }
    }

    val navigateTo: (BiliPaiNavKey) -> Unit = remember(navController) {
        { target ->
            navController = if (target == BiliPaiNavKey.MainHost) {
                BiliPaiNavBackStackController(listOf(BiliPaiNavKey.MainHost))
            } else {
                navController.push(target)
            }
        }
    }

    val replaceTop: (BiliPaiNavKey) -> Unit = remember(navController) {
        { target ->
            navController = navController.replaceTop(target)
        }
    }

    val chromeBgColor = AppSurfaceTokens.chromeBackground()
    val dividerColor = AppSurfaceTokens.divider()

    ProvideDesktopPowerSavingLocals(
        powerState = powerState,
        baseThemeConfig = appThemeConfig,
    ) {
        ProvideDesktopViewModelOwner {
            val effectiveThemeConfig = LocalAppThemeConfig.current
            DesktopNavigationInputHost(
                onBack = navigateBack,
                isTextInputActive = false,
                hasOverlayActive = playerState.activeDanmakuMenu != null,
                modifier = modifier
                    .fillMaxSize()
                    .background(chromeBgColor),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!playerState.isFullscreen) {
                        Win10TitleBar(
                            title = "BiliPai",
                            window = window,
                            windowState = windowState,
                            onMinimizeWindow = onMinimizeWindow,
                            onToggleMaximize = onToggleMaximize,
                            onCloseWindow = onCloseWindow,
                        )
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        val containerWidth = maxWidth
                        val layoutSpec = remember(containerWidth) {
                            DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(containerWidth)
                        }
                        val adaptiveInfo = remember(containerWidth, maxHeight) {
                            DesktopAdaptiveLayoutPolicy.resolveAdaptiveInfo(containerWidth, maxHeight)
                        }
                        val showBottomDock = !playerState.isFullscreen &&
                            navigationLayoutMode == DesktopNavigationBarLayoutMode.BOTTOM_DOCK
                        val dockMode = remember(
                            homeSettings.isBottomBarLiquidGlassEnabled,
                            homeSettings.isBottomBarBlurEnabled,
                            effectiveThemeConfig.liquidGlassEnabled,
                            effectiveThemeConfig.bottomBarBlurEnabled,
                        ) {
                            when {
                                homeSettings.isBottomBarLiquidGlassEnabled && effectiveThemeConfig.liquidGlassEnabled ->
                                    FloatingBottomBarMode.LiquidGlass
                                homeSettings.isBottomBarBlurEnabled && effectiveThemeConfig.bottomBarBlurEnabled ->
                                    FloatingBottomBarMode.Blur
                                else -> FloatingBottomBarMode.None
                            }
                        }
                        val dockBackdropSource = if (
                            showBottomDock &&
                            homeSettings.isBottomBarFloating &&
                            dockMode != FloatingBottomBarMode.None
                        ) {
                            rememberChromeBackdropSource()
                        } else {
                            null
                        }
                        val bottomBarContentPadding = if (showBottomDock) {
                            if (homeSettings.isBottomBarFloating) 76.dp else 64.dp
                        } else {
                            0.dp
                        }

                        ProvideRuntimeVisualGuard(
                            widthSizeClass = adaptiveInfo.windowSizeClass.widthSizeClass,
                        ) {
                            CompositionLocalProvider(
                                LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
                                LocalAppWindowAdaptiveInfo provides adaptiveInfo,
                                LocalBottomBarVisible provides showBottomDock,
                                LocalBottomBarContentPadding provides bottomBarContentPadding,
                                LocalSetBottomBarVisible provides { _ -> },
                            ) {
                                val renderSideBar: @Composable () -> Unit = {
                                    DesktopNavigationSideBar(
                                        activeItem = activeSidebarItem,
                                        visibleItems = visibleSidebarItems,
                                        appNavigationSettings = appNavigationSettings,
                                        uiSkinDecoration = bottomBarUiSkinDecoration,
                                        hazeState = mainHazeState,
                                        onItemClick = { item ->
                                            navigateTo(DesktopAdaptiveLayoutPolicy.navKeyForSidebarItem(item))
                                        },
                                        onSidebarExpandedChange = { expanded ->
                                            scope.launch {
                                                SettingsManager.setSidebarExpanded(platformContext, expanded)
                                            }
                                        },
                                        onAccountSwitchClick = if (appNavigationSettings.sidebarAccountSwitcherEnabled) {
                                            {
                                                navigateTo(
                                                    if (TokenManager.midCache != null) BiliPaiNavKey.Profile else BiliPaiNavKey.Login
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                val renderBottomDock: @Composable (Modifier) -> Unit = { dockHostModifier ->
                                    DesktopBottomNavigationDock(
                                        visibleItems = visibleSidebarItems,
                                        activeItem = activeSidebarItem,
                                        appNavigationSettings = appNavigationSettings,
                                        homeSettings = homeSettings,
                                        effectiveThemeConfig = effectiveThemeConfig,
                                        dockMode = dockMode,
                                        containerWidth = containerWidth,
                                        backdrop = dockBackdropSource?.backdrop,
                                        hazeState = mainHazeState,
                                        uiSkinDecoration = bottomBarUiSkinDecoration,
                                        dividerColor = dividerColor,
                                        onItemClick = { item ->
                                            navigateTo(DesktopAdaptiveLayoutPolicy.navKeyForSidebarItem(item))
                                        },
                                        modifier = dockHostModifier,
                                    )
                                }

                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (!playerState.isFullscreen &&
                                        navigationLayoutMode == DesktopNavigationBarLayoutMode.LEFT_SIDEBAR
                                    ) {
                                        renderSideBar()
                                        VerticalDivider(
                                            thickness = 0.5.dp,
                                            color = dividerColor,
                                        )
                                    }

                                    val contentModifier = Modifier
                                        .fillMaxSize()
                                        .background(chromeBgColor)
                                        .then(
                                            if (mainHazeState != null) {
                                                Modifier.hazeSourceCompat(mainHazeState)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(dockBackdropSource?.modifier ?: Modifier)

                                    val routeHostContent: @Composable () -> Unit = {
                                        val isPlayerRoute = isDesktopPlayerRoute(currentKey)
                                        val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
                                        val globalWallpaperUri = LocalGlobalWallpaperUri.current
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            if (!isPlayerRoute) {
                                                if (globalWallpaperVisible && globalWallpaperUri.isNotBlank()) {
                                                    val isDarkBg = chromeBgColor.luminance() < 0.5f
                                                    val appearance = remember(
                                                        homeSettings.homeWallpaperEffectMode,
                                                        isDarkBg,
                                                    ) {
                                                        resolveHomeWallpaperBackdropAppearance(
                                                            hasWallpaper = true,
                                                            effectMode = homeSettings.homeWallpaperEffectMode,
                                                            isDarkTheme = isDarkBg,
                                                            isDataSaverActive = false,
                                                            globalWallpaper = true,
                                                        )
                                                    }
                                                    HomeWallpaperBackdrop(
                                                        wallpaperUri = globalWallpaperUri,
                                                        appearance = appearance,
                                                        baseColor = chromeBgColor,
                                                        reuseGlobalSource = false,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    ThemeAtmosphereBackdrop(
                                                        baseColor = chromeBgColor,
                                                        showSkinTopArtwork = false,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                            }
                                            DesktopFeatureRouteHost(
                                                currentKey = currentKey,
                                                controller = controller,
                                                powerController = powerController,
                                                layoutSpec = layoutSpec,
                                                pipActive = pipActive,
                                                narrowPaneTab = narrowPaneTab,
                                                onNarrowPaneTabChange = { narrowPaneTab = it },
                                                dualPaneSideTab = dualPaneSideTab,
                                                onDualPaneSideTabChange = { dualPaneSideTab = it },
                                                onRestoreFromPiP = onTogglePiP,
                                                onRequestFullscreenToggle = onRequestFullscreenToggle,
                                                onNavigate = navigateTo,
                                                onReplaceTop = replaceTop,
                                                onBack = { navigateBack() },
                                                appThemeConfig = effectiveThemeConfig,
                                            )
                                        }
                                    }

                                    if (showBottomDock && isDesktopPlayerRoute(currentKey)) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .then(contentModifier),
                                            ) {
                                                routeHostContent()
                                            }
                                            renderBottomDock(Modifier.fillMaxWidth())
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        ) {
                                            Box(modifier = contentModifier) {
                                                routeHostContent()
                                            }
                                            if (showBottomDock) {
                                                renderBottomDock(
                                                    Modifier.align(Alignment.BottomCenter),
                                                )
                                            }
                                        }
                                    }

                                    if (!playerState.isFullscreen &&
                                        navigationLayoutMode == DesktopNavigationBarLayoutMode.RIGHT_SIDEBAR
                                    ) {
                                        VerticalDivider(
                                            thickness = 0.5.dp,
                                            color = dividerColor,
                                        )
                                        renderSideBar()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopNavigationSideBar(
    activeItem: BottomNavItem,
    visibleItems: List<BottomNavItem>,
    appNavigationSettings: AppNavigationSettings,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    hazeState: HazeState?,
    onItemClick: (BottomNavItem) -> Unit,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onAccountSwitchClick: (() -> Unit)?,
) {
    FrostedSideBar(
        currentItem = activeItem,
        onItemClick = onItemClick,
        hazeState = hazeState,
        visibleItems = visibleItems,
        itemLabels = appNavigationSettings.bottomBarItemLabels,
        uiSkinDecoration = uiSkinDecoration,
        sidebarExpanded = appNavigationSettings.sidebarExpanded,
        onSidebarExpandedChange = onSidebarExpandedChange,
        onAccountSwitchClick = onAccountSwitchClick,
    )
}

@Composable
private fun DesktopBottomNavigationDock(
    visibleItems: List<BottomNavItem>,
    activeItem: BottomNavItem,
    appNavigationSettings: AppNavigationSettings,
    homeSettings: HomeSettings,
    effectiveThemeConfig: AppThemeConfig,
    dockMode: FloatingBottomBarMode,
    containerWidth: Dp,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    dividerColor: Color,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showIcon = shouldShowBottomBarIcon(homeSettings.bottomBarLabelMode)
    val showText = shouldShowBottomBarText(homeSettings.bottomBarLabelMode)
    val blurIntensity = currentUnifiedBlurIntensity()

    if (homeSettings.isBottomBarFloating) {
        val activeIndex = visibleItems.indexOf(activeItem).coerceAtLeast(0)
        val barWidth = resolveBiliPaiFloatingBottomBarWidth(
            containerWidth = containerWidth,
            itemCount = visibleItems.size,
            minEdgePadding = 24.dp,
            labelMode = homeSettings.bottomBarLabelMode,
        )
        val dockHeight = resolveBiliPaiBottomBarDockHeight(
            searchExpanded = false,
            hasUiSkinDecoration = uiSkinDecoration != null,
        )
        val indicatorHeight = resolveBiliPaiBottomBarIndicatorHeight(dockHeight)
        val selectionColors = rememberFloatingBottomBarSelectionColors(
            glassEnabled = dockMode == FloatingBottomBarMode.LiquidGlass,
            iconStyle = SharedFloatingBottomBarIconStyle.MIUIX,
            hasSkinDecoration = uiSkinDecoration != null,
        )
        val containerColor = resolveBottomBarSurfaceColor(
            surfaceColor = AppSurfaceTokens.cardContainer(),
            blurEnabled = dockMode != FloatingBottomBarMode.None,
            blurIntensity = blurIntensity,
        )
        val indicatorColor = selectionColors.indicatorSurface ?: AppContentColors.accent()
        val liquidGlassTuning = LocalLiquidGlassRenderConfig.current.tuning
        val skinShellOverlay: (@Composable BoxScope.() -> Unit)? = uiSkinDecoration?.let { decoration ->
            {
                DesktopBottomBarSkinTrimOverlay(
                    decoration = decoration,
                    liquidGlassEnabled = dockMode == FloatingBottomBarMode.LiquidGlass,
                    blurEnabled = dockMode == FloatingBottomBarMode.Blur,
                    isFloating = true,
                )
            }
        }

        FloatingBottomBar(
            selectedIndex = { activeIndex },
            onSelected = { idx ->
                visibleItems.getOrNull(idx)?.let(onItemClick)
            },
            backdrop = backdrop,
            tabsCount = visibleItems.size,
            modifier = modifier
                .padding(bottom = 12.dp)
                .width(barWidth)
                .height(dockHeight),
            mode = dockMode,
            colors = FloatingBottomBarColors(
                containerColor = containerColor,
                indicatorColor = indicatorColor,
                contentColor = selectionColors.unselectedContent,
                activeContentColor = selectionColors.selectedContent,
            ),
            indicatorIdleSurfaceColorOverride = selectionColors.indicatorSurface,
            shellHeight = dockHeight,
            indicatorHeight = indicatorHeight,
            contentHorizontalPadding = resolveLiquidGlassIndicatorHorizontalInsetDp(
                requestedInsetDp = 12f,
                liquidGlassEnabled = dockMode == FloatingBottomBarMode.LiquidGlass,
            ).dp,
            liquidGlassTuning = liquidGlassTuning,
            shellOverlay = skinShellOverlay,
        ) {
            visibleItems.forEachIndexed { index, item ->
                val selected = item == activeItem
                val label = resolveBottomNavItemLabel(item, appNavigationSettings.bottomBarItemLabels)
                val skinIconPath = uiSkinDecoration?.iconPathFor(
                    item,
                    selected = selected,
                    visibleItems = visibleItems,
                )
                FloatingBottomBarItem(
                    onClick = { onItemClick(item) },
                    selected = selected,
                    itemIndex = index,
                    iconCrossScaleEnabled = homeSettings.navigationIconCrossScaleEnabled && skinIconPath == null,
                ) {
                    SharedBottomBarTabVisual(
                        item = item,
                        label = label,
                        selected = selected,
                        showIcon = showIcon,
                        showText = showText,
                        iconStyle = SharedFloatingBottomBarIconStyle.MIUIX,
                        skinIconPath = skinIconPath,
                        dynamicUnreadCount = 0,
                        labelScrimColor = Color.Transparent,
                        labelScrimAlpha = 0f,
                        hasSkinArtwork = !uiSkinDecoration?.bottomTrimImagePath.isNullOrBlank(),
                        reminderBadgeText = null,
                    )
                }
            }
        }
        return
    }

    val useBlur = dockMode != FloatingBottomBarMode.None && hazeState != null
    val dockedSurfaceColor = resolveBottomBarSurfaceColor(
        surfaceColor = AppSurfaceTokens.chromeBackground(),
        blurEnabled = useBlur && effectiveThemeConfig.bottomBarBlurEnabled,
        blurIntensity = blurIntensity,
    )
    AppSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .then(
                if (useBlur && hazeState != null) {
                    Modifier.unifiedBlur(
                        hazeState = hazeState,
                        surfaceType = BlurSurfaceType.BOTTOM_BAR,
                    )
                } else {
                    Modifier
                }
            ),
        color = if (uiSkinDecoration != null) Color.Transparent else dockedSurfaceColor,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (uiSkinDecoration != null) {
                DesktopBottomBarSkinTrimOverlay(
                    decoration = uiSkinDecoration,
                    liquidGlassEnabled = dockMode == FloatingBottomBarMode.LiquidGlass,
                    blurEnabled = dockMode == FloatingBottomBarMode.Blur,
                    isFloating = false,
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleItems.forEach { item ->
                        val selected = item == activeItem
                        val label = resolveBottomNavItemLabel(item, appNavigationSettings.bottomBarItemLabels)
                        val accentColor = AppContentColors.accent()
                        val contentColor = if (selected) accentColor else AppContentColors.secondaryText()
                        val itemBackground = if (selected) accentColor.copy(alpha = 0.12f) else Color.Transparent
                        val skinIconPath = uiSkinDecoration?.iconPathFor(
                            item,
                            selected = selected,
                            visibleItems = visibleItems,
                        )
                        Row(
                            modifier = Modifier
                                .clip(AppShapes.container(ContainerLevel.Card))
                                .background(itemBackground)
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showIcon) {
                                if (skinIconPath != null) {
                                    AsyncImage(
                                        model = localFileImageModel(skinIconPath),
                                        contentDescription = label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    AppIcon(
                                        imageVector = resolveHomeNavigationBarIcon(item, selected = selected),
                                        contentDescription = label,
                                        tint = contentColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (showText) {
                                AppText(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopBottomBarSkinTrimOverlay(
    decoration: BottomBarUiSkinDecoration,
    liquidGlassEnabled: Boolean,
    blurEnabled: Boolean,
    isFloating: Boolean,
) {
    val veilAlpha = when {
        liquidGlassEnabled -> if (!decoration.bottomTrimImagePath.isNullOrBlank()) 0.54f else decoration.liquidGlassTintOpacity.coerceIn(0.22f, 0.44f)
        blurEnabled -> if (isFloating) 0.80f else 0.78f
        isFloating -> 0.96f
        else -> 1.0f
    }
    val tint = if (liquidGlassEnabled) {
        decoration.liquidGlassSurfaceTint ?: decoration.bottomTrimTint
    } else {
        decoration.bottomTrimTint
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tint.copy(alpha = veilAlpha)),
    ) {
        val trimImagePath = decoration.bottomTrimImagePath
        if (!trimImagePath.isNullOrBlank()) {
            AsyncImage(
                model = localFileImageModel(trimImagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (liquidGlassEnabled) 0.78f else if (blurEnabled) 0.90f else 1f,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
