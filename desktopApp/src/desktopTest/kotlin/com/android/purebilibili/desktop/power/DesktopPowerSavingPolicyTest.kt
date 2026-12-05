package com.android.purebilibili.desktop.power

import com.android.purebilibili.core.bridge.AppLifecycleHooks
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerDecoderBackend
import com.android.purebilibili.core.player.PlayerDecoderStats
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.danmaku.engine.DesktopLibAssDanmakuEngine
import com.android.purebilibili.desktop.DesktopCoilConfig
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DesktopPowerSavingPolicyTest {

    private class FakeEngine(initialVideoEnabled: Boolean = true) : BiliPlayerEngine {
        private val mutableState = MutableStateFlow(
            PlayerEngineState(
                status = PlayerEngineStatus.READY,
                playing = true,
                videoEnabled = initialVideoEnabled,
                decoderStats = PlayerDecoderStats(
                    backend = if (initialVideoEnabled) PlayerDecoderBackend.HARDWARE else PlayerDecoderBackend.DISABLED,
                    videoOutputDriver = if (initialVideoEnabled) "gpu" else "null",
                ),
            )
        )
        override val state: StateFlow<PlayerEngineState> = mutableState.asStateFlow()
        val videoEnabledHistory = mutableListOf<Boolean>()

        override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) = Unit
        override fun play() { mutableState.update { it.copy(playing = true) } }
        override fun pause() { mutableState.update { it.copy(playing = false) } }
        override fun seekTo(positionMs: Long) = Unit
        override fun setSpeed(speed: Float) = Unit
        override fun setVolume(volume: Float) = Unit
        override fun setMute(muted: Boolean) = Unit
        override fun setVideoEnabled(enabled: Boolean) {
            videoEnabledHistory += enabled
            mutableState.update {
                it.copy(
                    videoEnabled = enabled,
                    decoderStats = it.decoderStats.copy(
                        videoOutputDriver = if (enabled) "gpu" else "null",
                        backend = if (enabled) PlayerDecoderBackend.HARDWARE else PlayerDecoderBackend.DISABLED,
                    ),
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
    fun `chrome backdrop recording pauses automatically during video playback, list scroll, and background`() {
        val idle = DesktopPowerSavingState()
        assertTrue(idle.chromeBackdropRecordingAllowed)
        assertFalse(idle.idleAnimationsPaused)
        assertEquals("0 FPS Idle", idle.targetComposeFpsLabel)

        val playingVideo = idle.copy(isVideoPlaying = true)
        assertFalse(playingVideo.chromeBackdropRecordingAllowed)

        val scrollingList = idle.copy(isListScrolling = true)
        assertFalse(scrollingList.chromeBackdropRecordingAllowed)

        val inTray = idle.copy(isForegroundActive = false)
        assertFalse(inTray.chromeBackdropRecordingAllowed)
        assertTrue(inTray.idleAnimationsPaused)
        assertEquals("0 FPS (Tray/Background)", inTray.targetComposeFpsLabel)
    }

    @Test
    fun `automatic power saving pauses haze blur on scroll or playback and disables glass in background`() {
        val richConfig = AppThemeConfig(
            headerBlurEnabled = true,
            bottomBarBlurEnabled = true,
            progressiveTopBlurEnabled = true,
            progressiveTopFadeEnabled = true,
            uiEntranceAnimationEnabled = true,
            globalDragFeedbackEnabled = true,
            runtimeVisualGuardEnabled = true,
            liquidGlassEnabled = true,
            playerGlassEnabled = true,
            popupGlassEnabled = true,
            nowPlayingGlassEnabled = true,
        )

        val resolvedBackground = DesktopPowerSavingPolicy.resolvePowerSavingThemeConfig(
            base = richConfig,
            state = DesktopPowerSavingState(isForegroundActive = false),
        )
        assertFalse(resolvedBackground.headerBlurEnabled)
        assertFalse(resolvedBackground.bottomBarBlurEnabled)
        assertFalse(resolvedBackground.progressiveTopBlurEnabled)
        assertFalse(resolvedBackground.liquidGlassEnabled)
        assertFalse(resolvedBackground.playerGlassEnabled)
        assertFalse(resolvedBackground.popupGlassEnabled)
        assertFalse(resolvedBackground.nowPlayingGlassEnabled)
        assertFalse(resolvedBackground.uiEntranceAnimationEnabled)

        val resolvedScrolling = DesktopPowerSavingPolicy.resolvePowerSavingThemeConfig(
            base = richConfig,
            state = DesktopPowerSavingState(isListScrolling = true),
        )
        assertFalse(resolvedScrolling.headerBlurEnabled)
        assertFalse(resolvedScrolling.bottomBarBlurEnabled)
        assertFalse(resolvedScrolling.progressiveTopBlurEnabled)

        val resolvedVideoPlaying = DesktopPowerSavingPolicy.resolvePowerSavingThemeConfig(
            base = richConfig,
            state = DesktopPowerSavingState(isVideoPlaying = true),
        )
        assertFalse(resolvedVideoPlaying.headerBlurEnabled)
        assertFalse(resolvedVideoPlaying.bottomBarBlurEnabled)
        assertFalse(resolvedVideoPlaying.progressiveTopBlurEnabled)
    }

    @Test
    fun `minimize to tray disables video output, trims coil cache, flips foreground flag, and restores cleanly`() {
        val engine = FakeEngine(initialVideoEnabled = true)
        val storage = PortableDataPaths.resolve()
        val session = DesktopPlayerSessionController(
            engine = engine,
            storageConfig = storage,
            danmakuEngineOverride = DesktopLibAssDanmakuEngine(flushAssToDisk = false),
        )
        var trimCalls = 0
        val power = DesktopPowerController(
            trimMemoryCache = { trimCalls++ },
        )

        try {
            assertTrue(power.state.value.isForegroundActive)
            assertFalse(AppLifecycleHooks.isInBackgroundFlow.value)

            power.onMinimizeToTray(session)
            assertFalse(power.state.value.isForegroundActive)
            assertTrue(AppLifecycleHooks.isInBackgroundFlow.value)
            assertFalse(session.engine.state.value.videoEnabled)
            assertEquals("null", session.engine.state.value.decoderStats.videoOutputDriver)
            assertTrue(session.uiState.value.listenMode)
            assertEquals(1, trimCalls)

            power.onRestoreFromTray(session)
            assertTrue(power.state.value.isForegroundActive)
            assertFalse(AppLifecycleHooks.isInBackgroundFlow.value)
            assertTrue(session.engine.state.value.videoEnabled)
            assertEquals("gpu", session.engine.state.value.decoderStats.videoOutputDriver)
            assertFalse(session.uiState.value.listenMode)

            // If user was already in listen mode before tray minimize, restore keeps listen mode active.
            session.setListenMode(true)
            power.onMinimizeToTray(session)
            power.onRestoreFromTray(session)
            assertTrue(session.uiState.value.listenMode)
            assertFalse(session.engine.state.value.videoEnabled)
        } finally {
            session.close()
        }
    }

    @Test
    fun `coil memory cache uses 128 to 256 MB bounds and soft trim executes safely`() {
        assertEquals(128L * 1024L * 1024L, DesktopCoilConfig.DEFAULT_MEMORY_CACHE_MAX_BYTES)
        assertEquals(256L * 1024L * 1024L, DesktopCoilConfig.MAX_ALLOWED_MEMORY_CACHE_BYTES)
        val before = DesktopCoilConfig.trimCount()
        val after = DesktopCoilConfig.trimMemoryCacheOnMinimize()
        assertEquals(before + 1, after)
    }
}
