package com.android.purebilibili.desktop.tray

import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import javax.swing.SwingUtilities

enum class DesktopTrayMenuAction {
    TOGGLE_PLAY_PAUSE,
    SHOW_MAIN_WINDOW,
    TOGGLE_PIP,
    TOGGLE_POWER_SAVING,
    EXIT_APP,
}

data class DesktopTrayState(
    val traySupported: Boolean = false,
    val installed: Boolean = false,
    val minimizedToTray: Boolean = false,
    val nowPlayingTitle: String = "BiliPai Desktop",
    val isPlaying: Boolean = false,
    val powerSavingSolidMode: Boolean = false,
    val deliveredNotifications: Int = 0,
    val lastNotificationTitle: String? = null,
)

interface DesktopTrayAdapter : AutoCloseable {
    val isSupported: Boolean
    fun install(
        tooltip: String,
        onAction: (DesktopTrayMenuAction) -> Unit,
    ): Boolean

    fun updateState(
        title: String,
        playing: Boolean,
        powerSavingSolidMode: Boolean,
    )

    fun displayNotification(title: String, body: String)
}

class AwtDesktopTrayAdapter : DesktopTrayAdapter {
    override val isSupported: Boolean
        get() = runCatching { SystemTray.isSupported() }.getOrDefault(false)

    private var trayIcon: TrayIcon? = null
    private var titleItem: MenuItem? = null
    private var playPauseItem: MenuItem? = null
    private var powerSavingItem: MenuItem? = null

    override fun install(
        tooltip: String,
        onAction: (DesktopTrayMenuAction) -> Unit,
    ): Boolean {
        if (!isSupported) return false
        if (trayIcon != null) return true
        return runCatching {
            val statusItem = MenuItem("BiliPai Desktop").apply { isEnabled = false }
            val playItem = MenuItem("播放 / 暂停").apply {
                addActionListener { onAction(DesktopTrayMenuAction.TOGGLE_PLAY_PAUSE) }
            }
            val showItem = MenuItem("显示主窗口").apply {
                addActionListener { onAction(DesktopTrayMenuAction.SHOW_MAIN_WINDOW) }
            }
            val pipItem = MenuItem("切换置顶小窗 (PiP)").apply {
                addActionListener { onAction(DesktopTrayMenuAction.TOGGLE_PIP) }
            }
            val powerItem = MenuItem("极简省电模式: 关").apply {
                addActionListener { onAction(DesktopTrayMenuAction.TOGGLE_POWER_SAVING) }
            }
            val exitItem = MenuItem("退出 BiliPai").apply {
                addActionListener { onAction(DesktopTrayMenuAction.EXIT_APP) }
            }

            val popup = PopupMenu().apply {
                add(statusItem)
                addSeparator()
                add(playItem)
                add(showItem)
                add(pipItem)
                add(powerItem)
                addSeparator()
                add(exitItem)
            }

            val icon = TrayIcon(createTrayIconImage(), tooltip, popup).apply {
                isImageAutoSize = true
                addActionListener { onAction(DesktopTrayMenuAction.SHOW_MAIN_WINDOW) }
            }
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
            titleItem = statusItem
            playPauseItem = playItem
            powerSavingItem = powerItem
            true
        }.getOrDefault(false)
    }

    override fun updateState(
        title: String,
        playing: Boolean,
        powerSavingSolidMode: Boolean,
    ) {
        val icon = trayIcon ?: return
        val shortTitle = title.trim().ifBlank { "BiliPai Desktop" }.take(40)
        SwingUtilities.invokeLater {
            runCatching {
                icon.toolTip = "BiliPai - $shortTitle"
                titleItem?.label = shortTitle
                playPauseItem?.label = if (playing) "暂停播放" else "继续播放"
                powerSavingItem?.label = if (powerSavingSolidMode) "极简省电模式: 开" else "极简省电模式: 关"
            }
        }
    }

    override fun displayNotification(title: String, body: String) {
        val icon = trayIcon ?: return
        SwingUtilities.invokeLater {
            runCatching {
                icon.displayMessage(
                    title.ifBlank { "BiliPai" },
                    body,
                    TrayIcon.MessageType.INFO,
                )
            }
        }
    }

    override fun close() {
        val icon = trayIcon ?: return
        trayIcon = null
        titleItem = null
        playPauseItem = null
        powerSavingItem = null
        runCatching {
            SystemTray.getSystemTray().remove(icon)
        }
    }

    private fun createTrayIconImage(): BufferedImage {
        val size = 32
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(0xFB, 0x72, 0x99)
            g.fillRoundRect(2, 4, 28, 24, 8, 8)
            g.color = Color.WHITE
            g.stroke = BasicStroke(2.2f)
            g.drawLine(10, 2, 14, 5)
            g.drawLine(22, 2, 18, 5)
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 14)
            g.drawString("B", 11, 21)
        } finally {
            g.dispose()
        }
        return image
    }
}

class DesktopTrayController(
    private val powerController: DesktopPowerController,
    private val playerController: DesktopPlayerSessionController,
    private val adapter: DesktopTrayAdapter = AwtDesktopTrayAdapter(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val onShowMainWindow: () -> Unit = {},
    private val onHideMainWindow: () -> Unit = {},
    private val onTogglePiP: () -> Unit = {},
    private val onExitApp: () -> Unit = {},
) : AutoCloseable {

    private val mutableState = MutableStateFlow(
        DesktopTrayState(
            traySupported = adapter.isSupported,
        )
    )
    val state: StateFlow<DesktopTrayState> = mutableState.asStateFlow()

    private var installed = false
    private var notificationJob: Job? = null
    private var syncJob: Job? = null

    fun start() {
        if (!installed) {
            installed = adapter.install(tooltip = "BiliPai (Windows 10)") { action ->
                handleMenuAction(action)
            }
            mutableState.update { it.copy(installed = installed) }
        }
        if (notificationJob == null) {
            notificationJob = scope.launch {
                PushNotificationBridge.observeDesktopNotifications().collect { payload ->
                    onDesktopNotification(payload)
                }
            }
        }
        if (syncJob == null) {
            syncJob = scope.launch {
                launch {
                    playerController.uiState.collect { ui ->
                        val playing = ui.engineState.playing
                        mutableState.update {
                            it.copy(
                                nowPlayingTitle = ui.title,
                                isPlaying = playing,
                            )
                        }
                        adapter.updateState(
                            title = ui.title,
                            playing = playing,
                            powerSavingSolidMode = powerController.state.value.powerSavingSolidMode,
                        )
                    }
                }
                launch {
                    powerController.state.collect { power ->
                        mutableState.update {
                            it.copy(powerSavingSolidMode = power.powerSavingSolidMode)
                        }
                        val ui = playerController.uiState.value
                        adapter.updateState(
                            title = ui.title,
                            playing = ui.engineState.playing,
                            powerSavingSolidMode = power.powerSavingSolidMode,
                        )
                    }
                }
            }
        }
    }

    fun minimizeToTray() {
        powerController.onMinimizeToTray(playerController)
        mutableState.update { it.copy(minimizedToTray = true) }
        onHideMainWindow()
    }

    fun restoreFromTray() {
        powerController.onRestoreFromTray(playerController)
        mutableState.update { it.copy(minimizedToTray = false) }
        onShowMainWindow()
    }

    fun handleMenuAction(action: DesktopTrayMenuAction) {
        when (action) {
            DesktopTrayMenuAction.TOGGLE_PLAY_PAUSE -> playerController.togglePlayPause()
            DesktopTrayMenuAction.SHOW_MAIN_WINDOW -> restoreFromTray()
            DesktopTrayMenuAction.TOGGLE_PIP -> {
                if (mutableState.value.minimizedToTray) {
                    restoreFromTray()
                }
                onTogglePiP()
            }
            DesktopTrayMenuAction.TOGGLE_POWER_SAVING -> {
                powerController.togglePowerSavingSolidMode()
            }
            DesktopTrayMenuAction.EXIT_APP -> onExitApp()
        }
    }

    internal fun onDesktopNotification(payload: PushNotificationPayload) {
        adapter.displayNotification(payload.title, payload.body)
        mutableState.update {
            it.copy(
                deliveredNotifications = it.deliveredNotifications + 1,
                lastNotificationTitle = payload.title,
            )
        }
    }

    override fun close() {
        notificationJob?.cancel()
        syncJob?.cancel()
        scope.cancel()
        runCatching { adapter.close() }
        installed = false
        mutableState.update { it.copy(installed = false) }
    }
}
