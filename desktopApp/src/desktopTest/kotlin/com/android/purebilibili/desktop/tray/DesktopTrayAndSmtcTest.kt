package com.android.purebilibili.desktop.tray

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.SystemMediaCommand
import com.android.purebilibili.core.player.SystemMediaMetadata
import com.android.purebilibili.core.player.SystemMediaPlaybackState
import com.android.purebilibili.danmaku.engine.DesktopLibAssDanmakuEngine
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.desktop.media.DesktopSmtcBridge
import com.android.purebilibili.desktop.media.DesktopSmtcMetadataFormatter
import com.android.purebilibili.desktop.media.DesktopSmtcPlaybackStatus
import com.android.purebilibili.desktop.media.SmtcNativeTransport
import com.android.purebilibili.desktop.player.DesktopPlaybackHooks
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopTrayAndSmtcTest {

    private class FakeSmtcTransport : SmtcNativeTransport {
        override val winRtSmtcAvailable: Boolean = true
        override val hotkeyHookActive: Boolean = true
        override val registeredHotkeysCount: Int = 4
        var started = false
        var closed = false
        var lastTitle: String? = null

        override fun start(onMediaCommand: (SystemMediaCommand) -> Unit) {
            started = true
        }

        override fun publishMetadata(metadata: com.android.purebilibili.desktop.media.DesktopSmtcFormattedMetadata) {
            lastTitle = metadata.title
        }

        override fun close() {
            closed = true
        }
    }

    private class FakeTrayAdapter : DesktopTrayAdapter {
        override val isSupported: Boolean = true
        var installed = false
        val notifications = mutableListOf<Pair<String, String>>()
        var lastPlaying: Boolean = false
        var lastSolidMode: Boolean = false

        override fun install(tooltip: String, onAction: (DesktopTrayMenuAction) -> Unit): Boolean {
            installed = true
            return true
        }

        override fun updateState(title: String, playing: Boolean, powerSavingSolidMode: Boolean) {
            lastPlaying = playing
            lastSolidMode = powerSavingSolidMode
        }

        override fun displayNotification(title: String, body: String) {
            notifications += title to body
        }

        override fun close() {
            installed = false
        }
    }

    private class FakeEngine : BiliPlayerEngine {
        private val mutableState = MutableStateFlow(PlayerEngineState(status = PlayerEngineStatus.READY, durationMs = 60_000L))
        override val state: StateFlow<PlayerEngineState> = mutableState.asStateFlow()

        override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) {
            mutableState.update { it.copy(playing = playWhenReady, positionMs = source.startPositionMs) }
        }
        override fun play() { mutableState.update { it.copy(playing = true) } }
        override fun pause() { mutableState.update { it.copy(playing = false) } }
        override fun seekTo(positionMs: Long) { mutableState.update { it.copy(positionMs = positionMs) } }
        override fun setSpeed(speed: Float) { mutableState.update { it.copy(speed = speed) } }
        override fun setVolume(volume: Float) { mutableState.update { it.copy(volume = volume) } }
        override fun setMute(muted: Boolean) { mutableState.update { it.copy(muted = muted) } }
        override fun setVideoEnabled(enabled: Boolean) {
            mutableState.update {
                it.copy(
                    videoEnabled = enabled,
                    decoderStats = it.decoderStats.copy(videoOutputDriver = if (enabled) "gpu" else "null"),
                )
            }
        }
        override fun setAnime4KShaders(paths: List<String>) = Unit
        override fun addExternalSubtitle(path: String) = Unit
        override fun setExternalSubtitleVisible(visible: Boolean) = Unit
        override fun setDanmakuAssTrack(path: String) = Unit
        override fun reloadDanmakuAssTrack() = Unit
        override fun attachWindowHandle(hwnd: Long) = Unit
        override fun close() = Unit
    }

    @Test
    fun `smtc formatter normalizes whitespace, fallbacks, artwork url, and timeline bounds`() {
        val blankFormatted = DesktopSmtcMetadataFormatter.format(
            SystemMediaMetadata(
                title = "   \n  ",
                artist = "",
                artworkUrl = "javascript:alert(1)",
                durationMs = -500L,
            )
        )
        assertEquals(DesktopSmtcMetadataFormatter.DEFAULT_TITLE, blankFormatted.title)
        assertEquals(DesktopSmtcMetadataFormatter.DEFAULT_ARTIST, blankFormatted.artist)
        assertEquals("", blankFormatted.artworkUrl)
        assertEquals(0L, blankFormatted.durationMs)

        val longTitle = "A".repeat(200)
        val normalFormatted = DesktopSmtcMetadataFormatter.format(
            SystemMediaMetadata(
                title = "  $longTitle  ",
                artist = "  UP主\t测试 ",
                album = "番剧合集",
                artworkUrl = "https://i0.hdslb.com/bfs/archive/cover.jpg",
                durationMs = 123_456L,
            )
        )
        assertTrue(normalFormatted.title.length <= DesktopSmtcMetadataFormatter.MAX_FIELD_LENGTH)
        assertTrue(normalFormatted.title.endsWith("…"))
        assertEquals("UP主 测试", normalFormatted.artist)
        assertEquals("https://i0.hdslb.com/bfs/archive/cover.jpg", normalFormatted.artworkUrl)
        assertEquals(123_456L, normalFormatted.durationMs)

        val (clampedPos, clampedDur) = DesktopSmtcMetadataFormatter.clampTimelinePosition(200_000L, 120_000L)
        assertEquals(120_000L, clampedPos)
        assertEquals(120_000L, clampedDur)
    }

    @Test
    fun `smtc bridge drives playback controls, seek, and next or previous hooks`() {
        val transport = FakeSmtcTransport()
        val smtc = DesktopSmtcBridge(transport = transport, enableNativeHook = true)
        var nextCalls = 0
        var prevCalls = 0

        val session = DesktopPlayerSessionController(
            engine = FakeEngine(),
            storageConfig = PortableDataPaths.resolve(),
            hooks = DesktopPlaybackHooks(
                onNextTrack = { nextCalls++ },
                onPreviousTrack = { prevCalls++ },
            ),
            danmakuEngineOverride = DesktopLibAssDanmakuEngine(flushAssToDisk = false),
            systemMediaBridge = smtc,
        )

        try {
            assertTrue(transport.started)
            session.loadMediaSource(
                source = PlaybackMediaSource.Single(url = "https://example.com/a.mp4"),
                title = "Win10 桌面播放器测试",
                bvid = "BV1test",
                playWhenReady = false,
            )
            assertEquals("Win10 桌面播放器测试", transport.lastTitle)
            assertEquals(DesktopSmtcPlaybackStatus.PAUSED, smtc.snapshot.value.status)

            smtc.dispatchCommand(SystemMediaCommand.PLAY)
            assertTrue(session.engine.state.value.playing)
            assertEquals(DesktopSmtcPlaybackStatus.PLAYING, smtc.snapshot.value.status)

            smtc.dispatchCommand(SystemMediaCommand.SEEK_TO, positionMs = 15_000L)
            assertEquals(15_000L, session.engine.state.value.positionMs)

            smtc.dispatchCommand(SystemMediaCommand.NEXT)
            smtc.dispatchCommand(SystemMediaCommand.PREVIOUS)
            assertEquals(1, nextCalls)
            assertEquals(1, prevCalls)

            smtc.updatePlaybackState(
                SystemMediaPlaybackState(playing = false, positionMs = 99_000L, durationMs = 60_000L, rate = 1.5f)
            )
            assertEquals(60_000L, smtc.snapshot.value.positionMs)
            assertEquals(1.5f, smtc.snapshot.value.rate)
        } finally {
            session.close()
            assertTrue(transport.closed)
        }
    }

    @Test
    fun `tray controller handles menu actions, tray power transitions, and desktop notifications`() = runBlocking {
        AppRuntimeContext.set(PlatformContext(AppPaths.resolve()))
        val engine = FakeEngine()
        val session = DesktopPlayerSessionController(
            engine = engine,
            storageConfig = PortableDataPaths.resolve(),
            danmakuEngineOverride = DesktopLibAssDanmakuEngine(flushAssToDisk = false),
        )
        val power = DesktopPowerController(trimMemoryCache = {})
        val adapter = FakeTrayAdapter()
        var shownCount = 0
        var hiddenCount = 0
        var pipToggles = 0
        var exitCount = 0

        val tray = DesktopTrayController(
            powerController = power,
            playerController = session,
            adapter = adapter,
            onShowMainWindow = { shownCount++ },
            onHideMainWindow = { hiddenCount++ },
            onTogglePiP = { pipToggles++ },
            onExitApp = { exitCount++ },
        )

        try {
            tray.start()
            assertTrue(tray.state.value.installed)

            tray.handleMenuAction(DesktopTrayMenuAction.TOGGLE_PLAY_PAUSE)
            assertTrue(session.engine.state.value.playing)

            tray.minimizeToTray()
            assertTrue(tray.state.value.minimizedToTray)
            assertEquals(1, hiddenCount)
            assertFalse(power.state.value.isForegroundActive)
            assertFalse(session.engine.state.value.videoEnabled)

            tray.handleMenuAction(DesktopTrayMenuAction.TOGGLE_POWER_SAVING)
            assertTrue(power.state.value.powerSavingSolidMode)

            tray.handleMenuAction(DesktopTrayMenuAction.TOGGLE_PIP)
            assertEquals(1, pipToggles)
            assertFalse(tray.state.value.minimizedToTray)
            assertEquals(1, shownCount)
            assertTrue(power.state.value.isForegroundActive)
            assertTrue(session.engine.state.value.videoEnabled)

            PushNotificationBridge.post(
                context = AppRuntimeContext.require(),
                payload = PushNotificationPayload(
                    id = "msg-1",
                    title = "收到一条新私信",
                    body = "UP主回复了你的评论",
                ),
            )
            // Wait briefly for coroutine collector on Dispatchers.Default.
            var waited = 0
            while (adapter.notifications.isEmpty() && waited < 40) {
                delay(25)
                waited++
            }
            assertEquals(listOf("收到一条新私信" to "UP主回复了你的评论"), adapter.notifications)
            assertEquals(1, tray.state.value.deliveredNotifications)

            tray.handleMenuAction(DesktopTrayMenuAction.EXIT_APP)
            assertEquals(1, exitCount)
        } finally {
            tray.close()
            session.close()
        }
    }
}
