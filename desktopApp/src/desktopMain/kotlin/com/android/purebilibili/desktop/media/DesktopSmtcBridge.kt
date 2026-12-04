package com.android.purebilibili.desktop.media

import com.android.purebilibili.core.player.NoOpSystemMediaBridge
import com.android.purebilibili.core.player.SystemMediaBridge
import com.android.purebilibili.core.player.SystemMediaCommand
import com.android.purebilibili.core.player.SystemMediaCommandHandler
import com.android.purebilibili.core.player.SystemMediaMetadata
import com.android.purebilibili.core.player.SystemMediaPlaybackState
import com.android.purebilibili.desktop.Win10BuildInfo
import com.android.purebilibili.desktop.Win10Compatibility
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class DesktopSmtcPlaybackStatus {
    IDLE,
    PLAYING,
    PAUSED,
    STOPPED,
}

data class DesktopSmtcFormattedMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val durationMs: Long,
) {
    val displayLine: String
        get() = if (artist.isNotBlank()) "$title - $artist" else title
}

data class DesktopSmtcSnapshot(
    val metadata: DesktopSmtcFormattedMetadata = DesktopSmtcMetadataFormatter.format(
        SystemMediaMetadata(title = "BiliPai Desktop"),
    ),
    val status: DesktopSmtcPlaybackStatus = DesktopSmtcPlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val rate: Float = 1f,
    val winRtSmtcAvailable: Boolean = false,
    val hotkeyHookActive: Boolean = false,
    val registeredHotkeysCount: Int = 0,
    val lastCommand: SystemMediaCommand? = null,
)

object DesktopSmtcMetadataFormatter {
    const val DEFAULT_TITLE = "BiliPai Desktop"
    const val DEFAULT_ARTIST = "Bilibili"
    const val MAX_FIELD_LENGTH = 128

    fun format(raw: SystemMediaMetadata): DesktopSmtcFormattedMetadata {
        val title = normalizeField(raw.title).ifBlank { DEFAULT_TITLE }
        val artist = normalizeField(raw.artist).ifBlank { DEFAULT_ARTIST }
        val album = normalizeField(raw.album)
        val artwork = raw.artworkUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("file://", ignoreCase = true)
        }.orEmpty()
        val durationMs = raw.durationMs.coerceAtLeast(0L)
        return DesktopSmtcFormattedMetadata(
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artwork,
            durationMs = durationMs,
        )
    }

    fun clampTimelinePosition(positionMs: Long, durationMs: Long): Pair<Long, Long> {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val safePos = if (safeDuration > 0L) {
            positionMs.coerceIn(0L, safeDuration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        return safePos to safeDuration
    }

    private fun normalizeField(value: String): String {
        val collapsed = value.replace(Regex("\\s+"), " ").trim()
        return if (collapsed.length > MAX_FIELD_LENGTH) {
            collapsed.take(MAX_FIELD_LENGTH - 1).trimEnd() + "…"
        } else {
            collapsed
        }
    }
}

interface SmtcNativeTransport : AutoCloseable {
    val winRtSmtcAvailable: Boolean
    val hotkeyHookActive: Boolean
    val registeredHotkeysCount: Int

    fun start(onMediaCommand: (SystemMediaCommand) -> Unit)
    fun publishMetadata(metadata: DesktopSmtcFormattedMetadata) {}
    fun publishPlaybackState(status: DesktopSmtcPlaybackStatus, positionMs: Long, durationMs: Long, rate: Float) {}
}

private interface CombaseProbeLibrary : StdCallLibrary {
    fun RoInitialize(initType: Int): Int
    fun RoUninitialize()

    companion object {
        val INSTANCE: CombaseProbeLibrary? by lazy {
            runCatching {
                Native.load("combase", CombaseProbeLibrary::class.java, W32APIOptions.DEFAULT_OPTIONS)
            }.getOrNull()
        }
    }
}

class Win32SmtcNativeTransport(
    private val buildInfo: Win10BuildInfo = Win10Compatibility.probeWindowsBuildInfo(),
) : SmtcNativeTransport {
    companion object {
        private const val HOTKEY_PLAY_PAUSE = 0xB101
        private const val HOTKEY_NEXT_TRACK = 0xB102
        private const val HOTKEY_PREV_TRACK = 0xB103
        private const val HOTKEY_STOP = 0xB104

        private const val VK_MEDIA_NEXT_TRACK = 0xB0
        private const val VK_MEDIA_PREV_TRACK = 0xB1
        private const val VK_MEDIA_STOP = 0xB2
        private const val VK_MEDIA_PLAY_PAUSE = 0xB3

        private const val WM_HOTKEY = 0x0312
        private const val WM_QUIT = 0x0012
        private const val MOD_NOREPEAT = 0x4000
    }

    private val started = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)

    @Volatile
    private var messageHwnd: HWND? = null

    @Volatile
    private var hookThread: Thread? = null

    @Volatile
    override var winRtSmtcAvailable: Boolean = false
        private set

    @Volatile
    override var hotkeyHookActive: Boolean = false
        private set

    @Volatile
    override var registeredHotkeysCount: Int = 0
        private set

    override fun start(onMediaCommand: (SystemMediaCommand) -> Unit) {
        if (!buildInfo.isWindows || closed.get()) return
        if (!started.compareAndSet(false, true)) return

        winRtSmtcAvailable = buildInfo.isWin10_1903OrNewer && CombaseProbeLibrary.INSTANCE != null

        val readyLatch = CountDownLatch(1)
        val thread = Thread({
            val user32 = User32.INSTANCE
            val hInstance = Kernel32.INSTANCE.GetModuleHandle(null)
            val hwndMessageParent = HWND(Pointer.createConstant(-3L))
            val hwnd = runCatching {
                user32.CreateWindowEx(
                    0,
                    "STATIC",
                    "BiliPaiSmtcHost",
                    0,
                    0,
                    0,
                    0,
                    0,
                    hwndMessageParent,
                    null,
                    hInstance,
                    null,
                )
            }.getOrNull()
            messageHwnd = hwnd

            val hotkeyMap = listOf(
                HOTKEY_PLAY_PAUSE to (VK_MEDIA_PLAY_PAUSE to SystemMediaCommand.TOGGLE_PLAY_PAUSE),
                HOTKEY_NEXT_TRACK to (VK_MEDIA_NEXT_TRACK to SystemMediaCommand.NEXT),
                HOTKEY_PREV_TRACK to (VK_MEDIA_PREV_TRACK to SystemMediaCommand.PREVIOUS),
                HOTKEY_STOP to (VK_MEDIA_STOP to SystemMediaCommand.STOP),
            )

            val registeredIds = mutableListOf<Int>()
            if (hwnd != null) {
                hotkeyMap.forEach { (id, pair) ->
                    val (vk, _) = pair
                    val ok = runCatching {
                        user32.RegisterHotKey(hwnd, id, MOD_NOREPEAT, vk) ||
                            user32.RegisterHotKey(hwnd, id, 0, vk)
                    }.getOrDefault(false)
                    if (ok) {
                        registeredIds += id
                    }
                }
            }
            registeredHotkeysCount = registeredIds.size
            hotkeyHookActive = registeredIds.isNotEmpty()
            readyLatch.countDown()

            if (hwnd != null) {
                val msg = WinUser.MSG()
                while (!closed.get() && user32.GetMessage(msg, hwnd, 0, 0) > 0) {
                    if (msg.message == WM_HOTKEY) {
                        val id = msg.wParam?.toInt() ?: continue
                        val cmd = hotkeyMap.firstOrNull { it.first == id }?.second?.second
                        if (cmd != null) {
                            runCatching { onMediaCommand(cmd) }
                        }
                    }
                }
                registeredIds.forEach { id ->
                    runCatching { user32.UnregisterHotKey(hwnd.pointer, id) }
                }
                runCatching { user32.DestroyWindow(hwnd) }
            }
            messageHwnd = null
            hotkeyHookActive = false
            registeredHotkeysCount = 0
        }, "BiliPai-SMTC-Hotkey").apply {
            isDaemon = true
            start()
        }
        hookThread = thread
        runCatching { readyLatch.await(300, TimeUnit.MILLISECONDS) }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val hwnd = messageHwnd
        if (hwnd != null) {
            runCatching {
                User32.INSTANCE.PostMessage(hwnd, WM_QUIT, WPARAM(0L), LPARAM(0L))
            }
        }
        hookThread?.let { t ->
            if (Thread.currentThread() != t) {
                runCatching { t.join(500L) }
            }
        }
        hookThread = null
    }
}

class DesktopSmtcBridge(
    private val transport: SmtcNativeTransport = Win32SmtcNativeTransport(),
    enableNativeHook: Boolean = true,
) : SystemMediaBridge {

    private val mutableSnapshot = MutableStateFlow(
        DesktopSmtcSnapshot(
            winRtSmtcAvailable = transport.winRtSmtcAvailable,
            hotkeyHookActive = transport.hotkeyHookActive,
            registeredHotkeysCount = transport.registeredHotkeysCount,
        )
    )
    val snapshot: StateFlow<DesktopSmtcSnapshot> = mutableSnapshot.asStateFlow()

    @Volatile
    private var commandHandler: SystemMediaCommandHandler? = null

    @Volatile
    private var closed = false

    init {
        if (enableNativeHook) {
            transport.start { command ->
                dispatchCommand(command, positionMs = null)
            }
            mutableSnapshot.update {
                it.copy(
                    winRtSmtcAvailable = transport.winRtSmtcAvailable,
                    hotkeyHookActive = transport.hotkeyHookActive,
                    registeredHotkeysCount = transport.registeredHotkeysCount,
                )
            }
        }
    }

    override fun updateMetadata(metadata: SystemMediaMetadata) {
        if (closed) return
        val formatted = DesktopSmtcMetadataFormatter.format(metadata)
        transport.publishMetadata(formatted)
        mutableSnapshot.update { it.copy(metadata = formatted) }
    }

    override fun updatePlaybackState(state: SystemMediaPlaybackState) {
        if (closed) return
        val status = when {
            state.playing -> DesktopSmtcPlaybackStatus.PLAYING
            state.durationMs > 0L -> DesktopSmtcPlaybackStatus.PAUSED
            else -> DesktopSmtcPlaybackStatus.STOPPED
        }
        val (safePos, safeDuration) = DesktopSmtcMetadataFormatter.clampTimelinePosition(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
        )
        val safeRate = state.rate.coerceIn(0.1f, 8.0f)
        transport.publishPlaybackState(status, safePos, safeDuration, safeRate)
        mutableSnapshot.update {
            it.copy(
                status = status,
                positionMs = safePos,
                durationMs = safeDuration,
                rate = safeRate,
            )
        }
    }

    override fun setCommandHandler(handler: SystemMediaCommandHandler?) {
        commandHandler = handler
    }

    fun dispatchCommand(command: SystemMediaCommand, positionMs: Long? = null) {
        if (closed) return
        mutableSnapshot.update { it.copy(lastCommand = command) }
        commandHandler?.onCommand(command, positionMs)
    }

    override fun close() {
        if (closed) return
        closed = true
        commandHandler = null
        runCatching { transport.close() }
        mutableSnapshot.update {
            it.copy(
                status = DesktopSmtcPlaybackStatus.STOPPED,
                hotkeyHookActive = false,
                registeredHotkeysCount = 0,
            )
        }
    }

    companion object {
        fun createOrFallback(headless: Boolean = false): SystemMediaBridge {
            if (headless) return NoOpSystemMediaBridge
            return DesktopSmtcBridge(
                transport = Win32SmtcNativeTransport(),
                enableNativeHook = true,
            )
        }
    }
}
