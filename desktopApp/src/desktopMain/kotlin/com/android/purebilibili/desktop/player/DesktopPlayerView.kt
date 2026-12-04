package com.android.purebilibili.desktop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.mpv.resolveAwtComponentWindowHandle
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.rememberAppDeleteIcon
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppSparklesIcon
import com.android.purebilibili.core.ui.rememberAppSpeedIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOffIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import java.awt.Canvas
import java.awt.Cursor
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.HierarchyEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.awt.event.MouseWheelEvent
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Locale
import javax.swing.SwingUtilities
import javax.swing.Timer

@Composable
fun DesktopPlayerHostScreen(
    controller: DesktopPlayerSessionController,
    onRequestFullscreenToggle: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val uiState by controller.uiState.collectAsState()
    var drawerOpen by remember { mutableStateOf(true) }
    var hoveredDanmakuText by remember { mutableStateOf<String?>(null) }
    var danmakuInputText by remember { mutableStateOf("") }
    var isTextInputFocused by remember { mutableStateOf(false) }

    ProvideAppThemeConfig(AppThemeConfig(liquidGlassEnabled = false)) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0E1014))
                .onPreviewKeyEvent { event ->
                    val mapped = mapComposeKey(event.key) ?: return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            val action = controller.shortcutController.onKeyDown(
                                key = mapped,
                                shiftPressed = event.isShiftPressed,
                                ctrlOrAltOrMetaPressed = event.isCtrlPressed || event.isAltPressed || event.isMetaPressed,
                                isTextInputActive = isTextInputFocused,
                            ) ?: return@onPreviewKeyEvent false
                            if (action is DesktopPlayerShortcutAction.ToggleFullscreen) {
                                val next = !uiState.isFullscreen
                                controller.setFullscreen(next)
                                onRequestFullscreenToggle(next)
                                true
                            } else {
                                controller.handleShortcutAction(action)
                            }
                        }
                        KeyEventType.KeyUp -> {
                            val action = controller.shortcutController.onKeyUp(mapped)
                                ?: return@onPreviewKeyEvent false
                            controller.handleShortcutAction(action)
                        }
                        else -> false
                    }
                },
        ) {
            // Top bar docked outside Win32 HWND so Z-order is never occluded.
            if (!uiState.isFullscreen) {
                DesktopPlayerTopBar(
                    uiState = uiState,
                    hoveredDanmakuText = hoveredDanmakuText,
                    drawerOpen = drawerOpen,
                    onToggleDrawer = { drawerOpen = !drawerOpen },
                    onToggleListenMode = { controller.setListenMode(!uiState.listenMode) },
                    onToggleFullscreen = {
                        val next = !uiState.isFullscreen
                        controller.setFullscreen(next)
                        onRequestFullscreenToggle(next)
                    },
                )
            }

            // Middle region: Win32 HWND zero-copy video surface + docked side drawer.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color.Black),
                ) {
                    if (uiState.listenMode) {
                        ListenModePlaceholderPanel(
                            title = uiState.title,
                            decoderBackend = uiState.engineState.decoderStats.videoOutputDriver,
                            onSeekBackward = { controller.seekPodcastStep(forward = false) },
                            onSeekForward = { controller.seekPodcastStep(forward = true) },
                            onRestoreVideo = { controller.setListenMode(false) },
                        )
                    } else {
                        Win32MpvVideoCanvas(
                            controller = controller,
                            onHoveredDanmakuChanged = { hoveredDanmakuText = it },
                            onFullscreenRequested = {
                                val next = !uiState.isFullscreen
                                controller.setFullscreen(next)
                                onRequestFullscreenToggle(next)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                if (drawerOpen && !uiState.isFullscreen) {
                    DesktopPlayerSidePanel(
                        uiState = uiState,
                        controller = controller,
                        danmakuInputText = danmakuInputText,
                        onDanmakuInputChange = { danmakuInputText = it },
                        onSendDanmaku = {
                            if (danmakuInputText.isNotBlank()) {
                                controller.sendLocalDanmaku(danmakuInputText)
                                danmakuInputText = ""
                            }
                        },
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF161920)),
                    )
                }
            }

            // Bottom transport bar docked outside Win32 HWND.
            DesktopPlayerTransportBar(
                uiState = uiState,
                onTogglePlayPause = { controller.togglePlayPause() },
                onSeekTo = { controller.seekTo(it) },
                onToggleMute = { controller.toggleMute() },
                onVolumeChange = { controller.setVolume(it) },
                onToggleDanmaku = { controller.setDanmakuVisible(!uiState.danmakuVisible) },
                onToggleFullscreen = {
                    val next = !uiState.isFullscreen
                    controller.setFullscreen(next)
                    onRequestFullscreenToggle(next)
                },
            )
        }

        // Z-order safe lightweight popup Window for clicked/hovered danmaku actions.
        val menu = uiState.activeDanmakuMenu
        if (menu != null) {
            DanmakuActionPopupWindow(
                menu = menu,
                onDismiss = { controller.dismissDanmakuMenu() },
                onLike = { controller.likeDanmaku(menu.item) },
                onCopy = {
                    val copied = controller.copyDanmakuText(menu.item)
                    copyTextToClipboard(copied)
                },
                onBlock = { controller.blockDanmaku(menu.item) },
                onRecall = { controller.recallDanmaku(menu.item) },
            )
        }
    }
}

@Composable
fun Win32MpvVideoCanvas(
    controller: DesktopPlayerSessionController,
    onHoveredDanmakuChanged: (String?) -> Unit,
    onFullscreenRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canvas = remember {
        Canvas().apply {
            background = java.awt.Color.BLACK
            ignoreRepaint = true
            isFocusable = true
        }
    }

    DisposableEffect(canvas, controller) {
        var lastHwnd = 0L
        var lastHoverQueryMs = 0L
        var lastHoveredText: String? = null

        val boostTimer = Timer(60) {
            val action = controller.shortcutController.checkLongPressTick()
            if (action != null) {
                controller.handleShortcutAction(action)
            }
        }.apply {
            isRepeats = true
        }

        fun syncHandleIfReady() {
            val hwnd = resolveAwtComponentWindowHandle(canvas)
            if (hwnd != 0L && hwnd != lastHwnd) {
                lastHwnd = hwnd
                controller.attachWindowHandle(hwnd)
            }
        }

        val hierarchyListener = HierarchyEvent@{ e: HierarchyEvent ->
            if ((e.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong()) != 0L ||
                (e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong()) != 0L
            ) {
                syncHandleIfReady()
            }
        }

        val componentListener = object : ComponentAdapter() {
            override fun componentShown(e: ComponentEvent?) = syncHandleIfReady()
            override fun componentResized(e: ComponentEvent?) = syncHandleIfReady()
        }

        val mouseListener = object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                canvas.requestFocusInWindow()
                if (SwingUtilities.isLeftMouseButton(e) && e.clickCount == 2) {
                    controller.dismissDanmakuMenu()
                    onFullscreenRequested()
                    return
                }
                val menu = controller.openDanmakuActionMenu(
                    canvasX = e.x.toFloat(),
                    canvasY = e.y.toFloat(),
                    canvasWidth = canvas.width.toFloat(),
                    canvasHeight = canvas.height.toFloat(),
                    screenX = e.xOnScreen,
                    screenY = e.yOnScreen,
                )
                if (menu == null && SwingUtilities.isLeftMouseButton(e) && e.clickCount == 1) {
                    controller.togglePlayPause()
                }
            }

            override fun mouseExited(e: MouseEvent) {
                if (lastHoveredText != null) {
                    lastHoveredText = null
                    canvas.cursor = Cursor.getDefaultCursor()
                    onHoveredDanmakuChanged(null)
                }
            }
        }

        val mouseMotionListener = object : MouseMotionAdapter() {
            override fun mouseMoved(e: MouseEvent) {
                val now = System.currentTimeMillis()
                if (now - lastHoverQueryMs < 80L) return
                lastHoverQueryMs = now
                val hit = controller.hitTestDanmaku(
                    canvasX = e.x.toFloat(),
                    canvasY = e.y.toFloat(),
                    canvasWidth = canvas.width.toFloat(),
                    canvasHeight = canvas.height.toFloat(),
                )
                val nextText = hit?.item?.let { it.mergedOriginalText ?: it.text }
                if (nextText != lastHoveredText) {
                    lastHoveredText = nextText
                    canvas.cursor = if (nextText != null) {
                        Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                    } else {
                        Cursor.getDefaultCursor()
                    }
                    onHoveredDanmakuChanged(nextText)
                }
            }
        }

        val mouseWheelListener = { e: MouseWheelEvent ->
            controller.shortcutController.onMouseWheel(e.wheelRotation)?.let { action ->
                controller.handleShortcutAction(action)
            }
            Unit
        }

        val keyListener = object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                val mapped = mapAwtKeyCode(e.keyCode) ?: return
                if (mapped == DesktopShortcutKey.RIGHT && !e.isShiftDown && !boostTimer.isRunning) {
                    boostTimer.start()
                }
                val action = controller.shortcutController.onKeyDown(
                    key = mapped,
                    shiftPressed = e.isShiftDown,
                    ctrlOrAltOrMetaPressed = e.isControlDown || e.isAltDown || e.isMetaDown,
                ) ?: return
                if (action is DesktopPlayerShortcutAction.ToggleFullscreen) {
                    onFullscreenRequested()
                } else {
                    controller.handleShortcutAction(action)
                }
            }

            override fun keyReleased(e: KeyEvent) {
                val mapped = mapAwtKeyCode(e.keyCode) ?: return
                if (mapped == DesktopShortcutKey.RIGHT) {
                    boostTimer.stop()
                }
                val action = controller.shortcutController.onKeyUp(mapped) ?: return
                controller.handleShortcutAction(action)
            }
        }

        canvas.addHierarchyListener(hierarchyListener)
        canvas.addComponentListener(componentListener)
        canvas.addMouseListener(mouseListener)
        canvas.addMouseMotionListener(mouseMotionListener)
        canvas.addMouseWheelListener(mouseWheelListener)
        canvas.addKeyListener(keyListener)
        SwingUtilities.invokeLater { syncHandleIfReady() }

        onDispose {
            boostTimer.stop()
            canvas.removeHierarchyListener(hierarchyListener)
            canvas.removeComponentListener(componentListener)
            canvas.removeMouseListener(mouseListener)
            canvas.removeMouseMotionListener(mouseMotionListener)
            canvas.removeMouseWheelListener(mouseWheelListener)
            canvas.removeKeyListener(keyListener)
            if (lastHwnd != 0L && controller.engine.state.value.attachedWindowHandle == lastHwnd) {
                controller.attachWindowHandle(0L)
            }
        }
    }

    SwingPanel(
        factory = { canvas },
        modifier = modifier,
    )
}

@Composable
private fun DesktopPlayerTopBar(
    uiState: DesktopPlayerUiState,
    hoveredDanmakuText: String?,
    drawerOpen: Boolean,
    onToggleDrawer: () -> Unit,
    onToggleListenMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val styleTag = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) "MIUIX" else "MD3"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF14171E))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = uiState.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val stats = uiState.engineState.decoderStats
            val subtitleInfo = buildString {
                append("VO=${stats.videoOutputDriver.ifBlank { "gpu" }}")
                append(" | HWDEC=${stats.hwdecCurrent.ifBlank { "d3d11va" }}")
                if (stats.width > 0 && stats.height > 0) {
                    append(" | ${stats.width}x${stats.height}")
                }
                if (uiState.longPressBoostActive) {
                    append(" | 2.0x 快进中")
                }
                if (!hoveredDanmakuText.isNullOrBlank()) {
                    append(" | 命中弹幕: $hoveredDanmakuText")
                } else if (!uiState.statusBanner.isNullOrBlank()) {
                    append(" | ${uiState.statusBanner}")
                }
            }
            Text(
                text = subtitleInfo,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9AA4B2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        OutlinedButton(onClick = onToggleListenMode) {
            Icon(
                imageVector = rememberAppHeadphonesIcon(),
                contentDescription = "听视频",
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (uiState.listenMode) "退出听视频" else "听视频")
        }

        OutlinedButton(onClick = onToggleFullscreen) {
            Text(if (uiState.isFullscreen) "退出全屏 (Esc)" else "全屏 (F)")
        }

        IconButton(onClick = onToggleDrawer) {
            Icon(
                imageVector = rememberAppSettingsIcon(),
                contentDescription = "控制面板 ($styleTag)",
                tint = if (drawerOpen) Color(0xFFFB7299) else Color.White,
            )
        }
    }
}

@Composable
private fun DesktopPlayerTransportBar(
    uiState: DesktopPlayerUiState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleDanmaku: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val engineState = uiState.engineState
    val duration = engineState.durationMs.coerceAtLeast(0L)
    val position = engineState.positionMs.coerceIn(0L, duration.coerceAtLeast(1L))
    val fraction = if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF14171E))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Slider(
            value = fraction,
            onValueChange = { nextFraction ->
                if (duration > 0L) {
                    onSeekTo((duration * nextFraction).toLong())
                }
            },
            enabled = duration > 0L,
            modifier = Modifier.fillMaxWidth().height(24.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onTogglePlayPause,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB7299)),
            ) {
                Icon(
                    imageVector = rememberAppPlayIcon(),
                    contentDescription = if (engineState.playing) "暂停" else "播放",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (engineState.playing) "暂停" else "播放")
            }

            Text(
                text = "${formatDurationMs(position)} / ${formatDurationMs(duration)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
            )

            Spacer(Modifier.weight(1f))

            TextButton(onClick = onToggleDanmaku) {
                Icon(
                    imageVector = if (uiState.danmakuVisible) {
                        rememberAppVisibilityOnIcon()
                    } else {
                        rememberAppVisibilityOffIcon()
                    },
                    contentDescription = "弹幕开关",
                    tint = if (uiState.danmakuVisible) Color(0xFFFB7299) else Color.Gray,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (uiState.danmakuVisible) "弹幕开 (${uiState.danmakuCount})" else "弹幕关",
                    color = Color.White,
                )
            }

            TextButton(onClick = onToggleMute) {
                Text(
                    text = if (engineState.muted) "静音" else "音量 ${(engineState.volume * 100).toInt()}%",
                    color = Color.White,
                )
            }

            Slider(
                value = if (engineState.muted) 0f else engineState.volume.coerceIn(0f, 1.5f),
                onValueChange = onVolumeChange,
                valueRange = 0f..1.5f,
                modifier = Modifier.width(110.dp),
            )

            TextButton(onClick = onToggleFullscreen) {
                Text(if (uiState.isFullscreen) "窗口" else "全屏", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopPlayerSidePanel(
    uiState: DesktopPlayerUiState,
    controller: DesktopPlayerSessionController,
    danmakuInputText: String,
    onDanmakuInputChange: (String) -> Unit,
    onSendDanmaku: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Playback Speed
        SectionHeader("倍速播放", icon = {
            Icon(rememberAppSpeedIcon(), contentDescription = null, tint = Color(0xFFFB7299), modifier = Modifier.size(16.dp))
        })
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DEFAULT_PLAYBACK_SPEED_OPTIONS.forEach { speed ->
                FilterChip(
                    selected = kotlin.math.abs(uiState.engineState.speed - speed) < 0.01f,
                    onClick = { controller.setSpeed(speed) },
                    label = { Text("${speed}x") },
                )
            }
        }

        HorizontalDivider(color = Color(0xFF282D38))

        // Anime4K Preset (Default OFF)
        SectionHeader("Anime4K 超分 (默认关闭)", icon = {
            Icon(rememberAppSparklesIcon(), contentDescription = null, tint = Color(0xFFFB7299), modifier = Modifier.size(16.dp))
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Anime4KPresetMode.entries.forEach { mode ->
                val label = when (mode) {
                    Anime4KPresetMode.OFF -> "关闭"
                    Anime4KPresetMode.EFFICIENCY -> "效率档"
                    Anime4KPresetMode.QUALITY -> "质量档"
                }
                FilterChip(
                    selected = uiState.anime4KPreset == mode,
                    onClick = { controller.setAnime4KPreset(mode) },
                    label = { Text(label) },
                )
            }
        }

        HorizontalDivider(color = Color(0xFF282D38))

        // Quality / Audio / CDN selectors
        if (uiState.qualityOptions.isNotEmpty()) {
            SectionHeader("画质选择")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.qualityOptions.forEach { option ->
                    FilterChip(
                        selected = uiState.selectedQualityId == option.qualityId,
                        onClick = { controller.selectQuality(option.qualityId) },
                        label = { Text(option.label) },
                    )
                }
            }
        }
        if (uiState.audioOptions.isNotEmpty()) {
            SectionHeader("音轨选择")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.audioOptions.forEach { option ->
                    FilterChip(
                        selected = uiState.selectedAudioId == option.audioId,
                        onClick = { controller.selectAudioTrack(option.audioId) },
                        label = { Text(option.label) },
                    )
                }
            }
        }
        if (uiState.cdnOptions.isNotEmpty()) {
            SectionHeader("CDN 线路")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.cdnOptions.forEach { option ->
                    FilterChip(
                        selected = uiState.selectedCdnIndex == option.index,
                        onClick = { controller.selectCdn(option.index) },
                        label = { Text(option.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0xFF282D38))

        // External Subtitles (SRT / VTT / ASS / BCC / JSON)
        SectionHeader("外挂字幕 (SRT/VTT/ASS/BCC/JSON)")
        Text(
            text = uiState.subtitleTrackName?.let { "已加载: $it (${uiState.subtitleCues.size} 条)" } ?: "未加载外挂字幕",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9AA4B2),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    pickSubtitleFileToOpen()?.let { file ->
                        runCatching {
                            controller.importExternalSubtitle(file.name, Files.readAllBytes(file.toPath()))
                        }
                    }
                }
            ) {
                Text("导入字幕")
            }
            if (uiState.subtitleCues.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        controller.setSubtitleVisible(!uiState.engineState.externalSubtitleVisible)
                    }
                ) {
                    Text(if (uiState.engineState.externalSubtitleVisible) "隐藏字幕" else "显示字幕")
                }
            }
        }
        if (uiState.subtitleCues.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubtitleDocumentFormat.entries.forEach { format ->
                    TextButton(
                        onClick = {
                            pickSubtitleFileToSave("exported.${format.extension}")?.let { outFile ->
                                val content = controller.exportExternalSubtitle(format)
                                Files.writeString(outFile.toPath(), content, StandardCharsets.UTF_8)
                            }
                        }
                    ) {
                        Text("导出 ${format.name}")
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0xFF282D38))

        // Danmaku Send & Style
        SectionHeader("libass GPU 弹幕")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("开启弹幕渲染", color = Color.White, style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = uiState.danmakuVisible,
                onCheckedChange = { controller.setDanmakuVisible(it) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "弹幕不透明度 ${(uiState.danmakuStyle.opacity * 100).toInt()}%",
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { controller.setDanmakuOpacity(DANMAKU_DEFAULT_OPACITY) }) {
                Text("重置")
            }
        }
        Slider(
            value = uiState.danmakuStyle.opacity.coerceIn(0f, 1f),
            onValueChange = { controller.setDanmakuOpacity(it) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth().height(24.dp),
        )
        OutlinedTextField(
            value = danmakuInputText,
            onValueChange = onDanmakuInputChange,
            label = { Text("发送本地测试弹幕") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onSendDanmaku,
            enabled = danmakuInputText.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("发送弹幕到当前时间")
        }
        Text(
            text = "提示: 点击画面中弹幕可打开 点赞 / 复制 / 屏蔽 / 撤回 悬浮菜单",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9AA4B2),
        )
    }
}

@Composable
private fun ListenModePlaceholderPanel(
    title: String,
    decoderBackend: String,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onRestoreVideo: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = rememberAppHeadphonesIcon(),
            contentDescription = "听视频模式",
            tint = Color(0xFFFB7299),
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "听视频 / 播客模式 (vid=no, vo=${decoderBackend.ifBlank { "null" }})",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF9AA4B2),
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onSeekBackward) {
                Text("-15秒")
            }
            OutlinedButton(onClick = onSeekForward) {
                Text("+15秒")
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRestoreVideo) {
            Text("恢复视频画面 (vo=gpu, vid=auto)")
        }
    }
}

@Composable
private fun DanmakuActionPopupWindow(
    menu: DesktopDanmakuMenuState,
    onDismiss: () -> Unit,
    onLike: () -> Unit,
    onCopy: () -> Unit,
    onBlock: () -> Unit,
    onRecall: () -> Unit,
) {
    val dialogState = rememberDialogState(
        position = WindowPosition(menu.screenX.dp, menu.screenY.dp),
        size = DpSize(280.dp, 136.dp),
    )
    DialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        visible = true,
        title = "弹幕操作",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == androidx.compose.ui.input.key.Key.Escape) {
                onDismiss()
                true
            } else {
                false
            }
        },
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF394050), RoundedCornerShape(12.dp)),
            color = Color(0xF01B1F27),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = menu.item.mergedOriginalText ?: menu.item.text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PopupActionChip(
                        label = if (menu.liked) "已赞" else "点赞",
                        icon = {
                            Icon(
                                imageVector = if (menu.liked) rememberAppLikeFilledIcon() else rememberAppLikeIcon(),
                                contentDescription = "点赞",
                                tint = if (menu.liked) Color(0xFFFB7299) else Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        onClick = onLike,
                    )
                    PopupActionChip(label = "复制", onClick = onCopy)
                    PopupActionChip(
                        label = "屏蔽",
                        icon = {
                            Icon(
                                imageVector = rememberAppDeleteIcon(),
                                contentDescription = "屏蔽",
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        onClick = onBlock,
                    )
                    PopupActionChip(label = "撤回", onClick = onRecall)
                }
            }
        }
    }
}

@Composable
private fun PopupActionChip(
    label: String,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2B313D))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon?.invoke()
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.invoke()
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds / 60L) % 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun copyTextToClipboard(text: String) {
    runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }
}

private fun pickSubtitleFileToOpen(): File? {
    val dialog = FileDialog(null as Frame?, "选择外挂字幕文件", FileDialog.LOAD).apply {
        isMultipleMode = false
        setFilenameFilter { _, name ->
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            ext in setOf("srt", "vtt", "ass", "ssa", "bcc", "json")
        }
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return Paths.get(dir, file).toFile()
}

private fun pickSubtitleFileToSave(defaultName: String): File? {
    val dialog = FileDialog(null as Frame?, "导出字幕文件", FileDialog.SAVE).apply {
        file = defaultName
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return Paths.get(dir, file).toFile()
}
