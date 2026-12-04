package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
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
import com.android.purebilibili.desktop.PortableStorageConfig
import com.android.purebilibili.desktop.Win10RuntimePolicy
import com.android.purebilibili.desktop.media.DesktopSmtcBridge
import com.android.purebilibili.desktop.player.DesktopPlayerHostScreen
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.navigation.DesktopBackNavigationPolicy
import com.android.purebilibili.navigation3.BiliPaiNavBackStackController
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.DesktopNav3BackDispatcher
import com.android.purebilibili.navigation3.DesktopNavigationInputHost
import com.android.purebilibili.navigation3.resolveInitialBiliPaiBackStack
import kotlinx.coroutines.flow.distinctUntilChanged
import java.awt.Window

@Composable
fun DesktopShellScreen(
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
    runtimePolicy: Win10RuntimePolicy,
    storageConfig: PortableStorageConfig,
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
    val smtcSnapshot by (
        (controller.systemMediaBridge as? DesktopSmtcBridge)?.snapshot?.collectAsState()
            ?: remember { mutableStateOf(null) }
        )

    var navController by remember {
        mutableStateOf(
            BiliPaiNavBackStackController(
                backStack = resolveInitialBiliPaiBackStack(),
            )
        )
    }
    var narrowPaneTab by remember { mutableStateOf(DesktopNarrowPaneTab.VIDEO) }
    var dualPaneSideTab by remember { mutableStateOf(DesktopDualPaneSideTab.COMMENTS) }
    var quickInputUrl by remember { mutableStateOf("") }
    var isTextInputActive by remember { mutableStateOf(false) }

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

    ProvideDesktopPowerSavingLocals(
        powerState = powerState,
        baseThemeConfig = AppThemeConfig(
            headerBlurEnabled = !powerState.powerSavingSolidMode,
            bottomBarBlurEnabled = false,
            progressiveTopBlurEnabled = !powerState.powerSavingSolidMode,
            liquidGlassEnabled = false,
        ),
    ) {
        DesktopNavigationInputHost(
            onBack = navigateBack,
            isTextInputActive = isTextInputActive,
            hasOverlayActive = playerState.activeDanmakuMenu != null,
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0E1014)),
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
                        onTogglePowerSavingMode = { powerController.togglePowerSavingSolidMode() },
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

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (!playerState.isFullscreen) {
                            DesktopNavigationRailColumn(
                                activeDestination = activeDestination,
                                onSelectDestination = { destination ->
                                    if (destination == DesktopNavDestination.LISTEN_VIDEO) {
                                        controller.setListenMode(true)
                                    } else if (destination == DesktopNavDestination.PLAYER && playerState.listenMode) {
                                        controller.setListenMode(false)
                                    }
                                    navigateTo(destination.navKey)
                                },
                            )
                        }

                        // Main workspace area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFF101319)),
                        ) {
                            when (activeDestination) {
                                DesktopNavDestination.PLAYER,
                                DesktopNavDestination.LISTEN_VIDEO -> {
                                    DesktopAdaptivePlayerWorkspace(
                                        controller = controller,
                                        layoutSpec = layoutSpec,
                                        pipActive = pipActive,
                                        narrowPaneTab = narrowPaneTab,
                                        onNarrowPaneTabChange = { narrowPaneTab = it },
                                        dualPaneSideTab = dualPaneSideTab,
                                        onDualPaneSideTabChange = { dualPaneSideTab = it },
                                        onRestoreFromPiP = onTogglePiP,
                                        onRequestFullscreenToggle = onRequestFullscreenToggle,
                                    )
                                }

                                else -> {
                                    DesktopDestinationWorkspace(
                                        destination = activeDestination,
                                        currentKey = currentKey,
                                        backStackDepth = navController.backStack.size,
                                        layoutSpec = layoutSpec,
                                        runtimePolicy = runtimePolicy,
                                        storageConfig = storageConfig,
                                        powerController = powerController,
                                        controller = controller,
                                        smtcDisplay = smtcSnapshot?.metadata?.displayLine,
                                        quickInputUrl = quickInputUrl,
                                        onQuickInputChange = { quickInputUrl = it },
                                        onOpenPlayer = {
                                            navigateTo(DesktopNavDestination.PLAYER.navKey)
                                        },
                                        onNavigate = navigateTo,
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
    NavigationRail(
        modifier = Modifier
            .width(DesktopAdaptiveLayoutPolicy.COMPACT_RAIL_WIDTH_DP)
            .fillMaxHeight(),
        containerColor = Color(0xFF141821),
        contentColor = Color(0xFFDCE2EC),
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
                    selectedIconColor = Color(0xFFFB7299),
                    selectedTextColor = Color(0xFFFB7299),
                    indicatorColor = Color(0x28FB7299),
                    unselectedIconColor = Color(0xFF8C96A6),
                    unselectedTextColor = Color(0xFF8C96A6),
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

@Composable
private fun DesktopAdaptivePlayerWorkspace(
    controller: DesktopPlayerSessionController,
    layoutSpec: DesktopAdaptiveLayoutSpec,
    pipActive: Boolean,
    narrowPaneTab: DesktopNarrowPaneTab,
    onNarrowPaneTabChange: (DesktopNarrowPaneTab) -> Unit,
    dualPaneSideTab: DesktopDualPaneSideTab,
    onDualPaneSideTabChange: (DesktopDualPaneSideTab) -> Unit,
    onRestoreFromPiP: () -> Unit,
    onRequestFullscreenToggle: (Boolean) -> Unit,
) {
    val playerState by controller.uiState.collectAsState()

    if (pipActive) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "当前视频正在置顶画中画小窗播放",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                Text(
                    text = playerState.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF9AA4B2),
                )
                Button(
                    onClick = onRestoreFromPiP,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB7299)),
                ) {
                    Text("关闭小窗并恢复主窗口画面")
                }
            }
        }
        return
    }

    if (playerState.isFullscreen) {
        DesktopPlayerHostScreen(
            controller = controller,
            onRequestFullscreenToggle = onRequestFullscreenToggle,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    if (layoutSpec.isDualPane) {
        // >= 960.dp: Dual-pane player/detail + comment/recommendation/controls sidebar
        Row(modifier = Modifier.fillMaxSize()) {
            DesktopPlayerHostScreen(
                controller = controller,
                onRequestFullscreenToggle = onRequestFullscreenToggle,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            DesktopPlayerCompanionSidebar(
                selectedTab = dualPaneSideTab,
                onSelectTab = onDualPaneSideTabChange,
                playerTitle = playerState.title,
                bvid = playerState.bvid,
                modifier = Modifier
                    .width(layoutSpec.sidebarWidthDp)
                    .fillMaxHeight(),
            )
        }
    } else {
        // < 960.dp: Collapses cleanly to single pane with tab switch
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161A23))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopNarrowPaneTab.entries.forEach { tab ->
                    val active = tab == narrowPaneTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) Color(0xFFFB7299) else Color(0xFF232936))
                            .clickable { onNarrowPaneTabChange(tab) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = tab.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "单栏适配 (<960dp)",
                    color = Color(0xFF8C96A6),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            when (narrowPaneTab) {
                DesktopNarrowPaneTab.VIDEO -> {
                    DesktopPlayerHostScreen(
                        controller = controller,
                        onRequestFullscreenToggle = onRequestFullscreenToggle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
                DesktopNarrowPaneTab.COMMENTS_AND_RECS -> {
                    DesktopPlayerCompanionSidebar(
                        selectedTab = dualPaneSideTab,
                        onSelectTab = onDualPaneSideTabChange,
                        playerTitle = playerState.title,
                        bvid = playerState.bvid,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopPlayerCompanionSidebar(
    selectedTab: DesktopDualPaneSideTab,
    onSelectTab: (DesktopDualPaneSideTab) -> Unit,
    playerTitle: String,
    bvid: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color(0xFF141720))
            .border(width = 0.5.dp, color = Color(0xFF262C38)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DesktopDualPaneSideTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) Color(0x33FB7299) else Color(0xFF1E232E))
                        .border(
                            width = 0.5.dp,
                            color = if (selected) Color(0xFFFB7299) else Color(0xFF2F3646),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color(0xFFFB7299) else Color(0xFFD5DCE6),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(color = Color(0xFF252B37))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = playerTitle.ifBlank { "等待加载视频" },
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (bvid.isNotBlank()) {
                Text(
                    text = "BV: $bvid",
                    color = Color(0xFF9AA4B2),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = when (selectedTab) {
                    DesktopDualPaneSideTab.COMMENTS -> "双栏评论区容器已就绪（>=960dp 展开 / <960dp 自动折叠单栏，Esc 与鼠标侧键 XButton1 返回上一页）"
                    DesktopDualPaneSideTab.RECOMMENDATIONS -> "双栏相关推荐 / 选集侧边栏已就绪（支持硬解 DASH / 弹幕 GPU 合成 / Anime4K）"
                    DesktopDualPaneSideTab.CONTROLS -> "右侧播放控制抽屉位于主播放画布控制面板内，也可在顶部使用 PiP 小窗与极简省电模式"
                },
                color = Color(0xFFB4BDCB),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DesktopDestinationWorkspace(
    destination: DesktopNavDestination,
    currentKey: BiliPaiNavKey,
    backStackDepth: Int,
    layoutSpec: DesktopAdaptiveLayoutSpec,
    runtimePolicy: Win10RuntimePolicy,
    storageConfig: PortableStorageConfig,
    powerController: DesktopPowerController,
    controller: DesktopPlayerSessionController,
    smtcDisplay: String?,
    quickInputUrl: String,
    onQuickInputChange: (String) -> Unit,
    onOpenPlayer: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
) {
    val powerState by powerController.state.collectAsState()
    val backdropRecordingAllowed = LocalChromeBackdropRecordingAllowed.current
    val listState = rememberLazyListState()

    // Pause backdrop recording whenever user scrolls desktop lists.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                powerController.setListScrolling(scrolling)
            }
    }

    val cards = remember(destination) {
        listOf(
            "当前路由" to "${currentKey.routeBase} (栈深度 $backStackDepth)",
            "自适应布局" to if (layoutSpec.isDualPane) "双栏模式 (${layoutSpec.widthDp.value.toInt()}dp >= 960dp)" else "单栏模式 (${layoutSpec.widthDp.value.toInt()}dp < 960dp)",
            "Win10 兼容性" to "Build ${runtimePolicy.buildInfo.buildNumber} | DWM暗色属性=${runtimePolicy.darkTitleBarDwmAttribute ?: "降级"} | Mica=${runtimePolicy.enableWin11MicaBackdrop}",
            "便携存储目录" to "${storageConfig.rootDir} (零 AppData 写入)",
            "极简省电与 0-FPS" to "backdropRecording=$backdropRecordingAllowed | solidMode=${powerState.powerSavingSolidMode} | idleAnimationsPaused=${powerState.idleAnimationsPaused}",
            "SMTC 媒体控制" to (smtcDisplay ?: "等待媒体播放"),
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BiliPai Desktop — ${destination.label}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = destination.tooltip,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9AA4B2),
                    )
                }
                Button(
                    onClick = onOpenPlayer,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB7299)),
                ) {
                    Text("进入播放器工作区")
                }
            }
        }

        item {
            Surface(
                color = Color(0xFF171B24),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, Color(0xFF2B3242), RoundedCornerShape(10.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "极简省电模式 (Power-Saving Solid Mode)",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "全局禁用 Haze 毛玻璃与非必要动画，静态页面保持 0 FPS",
                                color = Color(0xFF9AA4B2),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = powerState.powerSavingSolidMode,
                            onCheckedChange = { powerController.setPowerSavingSolidMode(it) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                PushNotificationBridge.post(
                                    context = AppRuntimeContext.require(),
                                    payload = PushNotificationPayload(
                                        id = "desktop-test-${System.currentTimeMillis()}",
                                        title = "BiliPai 桌面通知",
                                        body = "当前工作区: ${destination.label} · 静态 0 FPS 省电策略运行中",
                                    ),
                                )
                            }
                        ) {
                            Text("发送托盘通知测试")
                        }
                        TextButton(onClick = { onNavigate(BiliPaiNavKey.Settings) }) {
                            Text("打开设置路由")
                        }
                    }
                    if (quickInputUrl.isNotEmpty() || destination == DesktopNavDestination.HOME) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = quickInputUrl,
                                onValueChange = onQuickInputChange,
                                label = { Text("输入本地媒体路径或流地址测试播放") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (quickInputUrl.isNotBlank()) {
                                        controller.loadMediaSource(
                                            source = com.android.purebilibili.core.player.PlaybackMediaSource.Single(
                                                url = quickInputUrl.trim(),
                                            ),
                                            title = quickInputUrl.trim().substringAfterLast('/').substringAfterLast('\\')
                                                .ifBlank { "桌面媒体流" },
                                        )
                                        onOpenPlayer()
                                    }
                                },
                                enabled = quickInputUrl.isNotBlank(),
                            ) {
                                Text("播放")
                            }
                        }
                    }
                }
            }
        }

        items(cards) { (title, value) ->
            Surface(
                color = Color(0xFF151922),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, Color(0xFF252C3A), RoundedCornerShape(8.dp)),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = title,
                        color = Color(0xFFFB7299),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = value,
                        color = Color(0xFFE1E6EF),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
