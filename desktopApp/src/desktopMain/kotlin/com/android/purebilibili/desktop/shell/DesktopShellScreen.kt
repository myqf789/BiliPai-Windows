package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalMainHazeState
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.performance.ProvideRuntimeVisualGuard
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.desktop.PortableStorageConfig
import com.android.purebilibili.desktop.Win10RuntimePolicy
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.feature.home.components.FrostedSideBar
import com.android.purebilibili.feature.home.components.rememberBottomBarUiSkinDecoration
import com.android.purebilibili.navigation.resolveVisibleBottomBarItems
import com.android.purebilibili.navigation3.BiliPaiNavBackStackController
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.DesktopNav3BackDispatcher
import com.android.purebilibili.navigation3.DesktopNavigationInputHost
import com.android.purebilibili.navigation3.resolveInitialBiliPaiBackStack
import kotlinx.coroutines.launch
import java.awt.Window

@Composable
fun DesktopShellScreen(
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
    appThemeConfig: AppThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
    @Suppress("UNUSED_PARAMETER") homeSettings: HomeSettings = SettingsManager.getInitialHomeSettings(),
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
                        val layoutSpec = remember(maxWidth) {
                            DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(maxWidth)
                        }
                        val adaptiveInfo = remember(maxWidth, maxHeight) {
                            DesktopAdaptiveLayoutPolicy.resolveAdaptiveInfo(maxWidth, maxHeight)
                        }

                        ProvideRuntimeVisualGuard(
                            widthSizeClass = adaptiveInfo.windowSizeClass.widthSizeClass,
                        ) {
                            CompositionLocalProvider(
                                LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
                                LocalAppWindowAdaptiveInfo provides adaptiveInfo,
                                LocalBottomBarVisible provides false,
                                LocalBottomBarContentPadding provides 0.dp,
                                LocalSetBottomBarVisible provides { _ -> },
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (!playerState.isFullscreen) {
                                        FrostedSideBar(
                                            currentItem = activeSidebarItem,
                                            onItemClick = { item ->
                                                navigateTo(DesktopAdaptiveLayoutPolicy.navKeyForSidebarItem(item))
                                            },
                                            hazeState = mainHazeState,
                                            visibleItems = visibleSidebarItems,
                                            itemLabels = appNavigationSettings.bottomBarItemLabels,
                                            uiSkinDecoration = bottomBarUiSkinDecoration,
                                            sidebarExpanded = appNavigationSettings.sidebarExpanded,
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
                                        VerticalDivider(
                                            thickness = 0.5.dp,
                                            color = dividerColor,
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(chromeBgColor)
                                            .then(
                                                if (mainHazeState != null) {
                                                    Modifier.hazeSourceCompat(mainHazeState)
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                    ) {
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
                                        )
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
