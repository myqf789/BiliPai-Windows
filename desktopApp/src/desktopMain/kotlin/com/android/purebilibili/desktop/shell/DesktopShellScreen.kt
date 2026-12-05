package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppDynamicIcon
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.rememberAppHomeIcon
import com.android.purebilibili.core.ui.rememberAppInboxIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppSparklesIcon
import com.android.purebilibili.core.ui.rememberAppTvIcon
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.desktop.PortableStorageConfig
import com.android.purebilibili.desktop.Win10RuntimePolicy
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.navigation.DesktopBackNavigationPolicy
import com.android.purebilibili.navigation3.BiliPaiNavBackStackController
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.DesktopNav3BackDispatcher
import com.android.purebilibili.navigation3.DesktopNavigationInputHost
import com.android.purebilibili.navigation3.resolveInitialBiliPaiBackStack
import java.awt.Window

@Composable
fun DesktopShellScreen(
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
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
    val playerState by controller.uiState.collectAsState()
    val powerState by powerController.state.collectAsState()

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
        baseThemeConfig = AppThemeConfig(
            headerBlurEnabled = true,
            bottomBarBlurEnabled = false,
            progressiveTopBlurEnabled = true,
            liquidGlassEnabled = false,
        ),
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
                        title = buildString {
                            append("BiliPai Win10")
                            if (playerState.title.isNotBlank()) {
                                append(" — ")
                                append(playerState.title)
                            }
                        },
                        canNavigateBack = DesktopBackNavigationPolicy.resolveBackAction(
                            stackSize = navController.backStack.size,
                            isOnHomeTab = activeDestination == DesktopNavDestination.HOME,
                        ) != com.android.purebilibili.navigation.AppSystemBackAction.FINISH_ACTIVITY,
                        onNavigateBack = { navigateBack() },
                        window = window,
                        windowState = windowState,
                        powerState = powerState,
                        pipActive = pipActive,
                        onTogglePiP = onTogglePiP,
                        onMinimizeToTray = onMinimizeToTray,
                        onMinimizeWindow = onMinimizeWindow,
                        onToggleMaximize = onToggleMaximize,
                        onSnapLeft = onSnapLeft,
                        onSnapRight = onSnapRight,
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

                    CompositionLocalProvider(
                        LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
                        LocalAppWindowAdaptiveInfo provides adaptiveInfo,
                        LocalBottomBarVisible provides false,
                        LocalBottomBarContentPadding provides 0.dp,
                        LocalSetBottomBarVisible provides { _ -> },
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (!playerState.isFullscreen) {
                                DesktopNavigationRailColumn(
                                    activeDestination = activeDestination,
                                    onSelectDestination = { destination ->
                                        if (destination == DesktopNavDestination.PLAYER && playerState.listenMode) {
                                            controller.setListenMode(false)
                                        }
                                        navigateTo(destination.navKey)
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
                                    .background(chromeBgColor),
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

@Composable
private fun DesktopNavigationRailColumn(
    activeDestination: DesktopNavDestination,
    onSelectDestination: (DesktopNavDestination) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = AppContentColors.secondaryText()
    NavigationRail(
        modifier = Modifier
            .width(DesktopAdaptiveLayoutPolicy.COMPACT_RAIL_WIDTH_DP)
            .fillMaxHeight(),
        containerColor = AppSurfaceTokens.cardContainer(),
        contentColor = AppContentColors.primaryText(),
    ) {
        Spacer(Modifier.height(6.dp))
        DesktopNavDestination.entries.forEach { destination ->
            val selected = destination == activeDestination
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    Icon(
                        imageVector = iconForDestination(destination),
                        contentDescription = destination.label,
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = {
                    Text(
                        text = destination.label,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = accent,
                    selectedTextColor = accent,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = secondary,
                    unselectedTextColor = secondary,
                ),
            )
        }
    }
}

@Composable
private fun iconForDestination(destination: DesktopNavDestination): ImageVector = when (destination) {
    DesktopNavDestination.HOME -> rememberAppHomeIcon()
    DesktopNavDestination.DYNAMIC -> rememberAppDynamicIcon()
    DesktopNavDestination.LISTEN_VIDEO -> rememberAppHeadphonesIcon()
    DesktopNavDestination.LIVE -> rememberAppTvIcon()
    DesktopNavDestination.DOWNLOADS -> rememberAppDownloadIcon()
    DesktopNavDestination.LIBRARY -> rememberAppCollectionIcon()
    DesktopNavDestination.MESSAGES -> rememberAppInboxIcon()
    DesktopNavDestination.PLUGINS -> rememberAppSparklesIcon()
    DesktopNavDestination.SETTINGS -> rememberAppSettingsIcon()
    DesktopNavDestination.PLAYER -> rememberAppPlayIcon()
}
