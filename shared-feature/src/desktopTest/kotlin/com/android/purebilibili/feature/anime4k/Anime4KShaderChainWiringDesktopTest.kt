package com.android.purebilibili.feature.anime4k

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineAnime4KController
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.feature.anime4k.gl.Anime4KShaderRepository
import com.android.purebilibili.feature.video.player.DesktopPlaybackEngineFactory
import com.android.purebilibili.feature.video.player.SharedPlaybackEngineCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class Anime4KShaderChainWiringDesktopTest {

    @Test
    fun `loads Anime4K shader chains and hot-switches or clears BiliPlayerEngine and listen mode`(@TempDir tempDir: Path) {
        val dataRoot = tempDir.resolve("data").toAbsolutePath().normalize()
        val context = PlatformContext(AppPaths.resolve(overrideDataDir = dataRoot.toString()))

        val shaderDir = listOf(
            Paths.get("app/src/main/assets/anime4k"),
            Paths.get("../app/src/main/assets/anime4k"),
        ).map { it.toAbsolutePath().normalize() }.firstOrNull { Files.isDirectory(it) }
            ?: error("Could not locate app/src/main/assets/anime4k from ${Paths.get("").toAbsolutePath()}")

        val repository = Anime4KShaderRepository(context)
        val efficiencyFiles = repository.loadChain(Anime4KShaderChain.KAZUMI_EFFICIENCY)
        val qualityFiles = repository.loadChain(Anime4KShaderChain.KAZUMI_QUALITY)
        assertEquals(7, efficiencyFiles.size)
        assertEquals(6, qualityFiles.size)
        assertTrue(efficiencyFiles.all { it.passes.isNotEmpty() })

        val recordedShaderCalls = mutableListOf<List<String>>()
        val videoEnabledCalls = mutableListOf<Boolean>()
        val stateFlow = MutableStateFlow(PlayerEngineState())
        val fakeEngine = object : BiliPlayerEngine {
            override val state: StateFlow<PlayerEngineState> = stateFlow.asStateFlow()
            override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) = Unit
            override fun play() = Unit
            override fun pause() = Unit
            override fun seekTo(positionMs: Long) = Unit
            override fun setSpeed(speed: Float) = Unit
            override fun setVolume(volume: Float) = Unit
            override fun setMute(muted: Boolean) = Unit
            override fun setVideoEnabled(enabled: Boolean) {
                videoEnabledCalls += enabled
                stateFlow.value = stateFlow.value.copy(videoEnabled = enabled)
            }
            override fun setAnime4KShaders(paths: List<String>) {
                recordedShaderCalls += paths
                stateFlow.value = stateFlow.value.copy(activeAnime4KShaders = paths)
            }
            override fun addExternalSubtitle(path: String) = Unit
            override fun setExternalSubtitleVisible(visible: Boolean) = Unit
            override fun setDanmakuAssTrack(path: String) = Unit
            override fun reloadDanmakuAssTrack() = Unit
            override fun attachWindowHandle(hwnd: Long) = Unit
            override fun close() = Unit
        }

        val controller = PlayerEngineAnime4KController(fakeEngine)
        val appliedEfficiency = DesktopPlaybackEngineFactory.applyAnime4KChain(
            controller = controller,
            chain = Anime4KShaderChain.KAZUMI_EFFICIENCY,
            overrideDir = shaderDir.toString(),
            context = context,
        )
        assertEquals(7, appliedEfficiency.size)
        assertTrue(appliedEfficiency.all { Files.isRegularFile(Paths.get(it)) })
        assertEquals(appliedEfficiency, stateFlow.value.activeAnime4KShaders)

        val appliedQuality = DesktopPlaybackEngineFactory.applyAnime4KChain(
            controller = controller,
            chain = Anime4KShaderChain.KAZUMI_QUALITY,
            overrideDir = shaderDir.toString(),
            context = context,
        )
        assertEquals(6, appliedQuality.size)

        val cleared = DesktopPlaybackEngineFactory.applyAnime4KChain(
            controller = controller,
            chain = null,
            overrideDir = shaderDir.toString(),
            context = context,
        )
        assertTrue(cleared.isEmpty())
        assertEquals(Anime4KPresetMode.OFF, controller.activeMode)
        assertTrue(stateFlow.value.activeAnime4KShaders.isEmpty())
        assertEquals(3, recordedShaderCalls.size)

        val coordinator = SharedPlaybackEngineCoordinator(fakeEngine, controller)
        coordinator.setListenMode(true)
        assertTrue(coordinator.listenMode.value)
        assertFalse(stateFlow.value.videoEnabled)
        coordinator.setListenMode(false)
        assertFalse(coordinator.listenMode.value)
        assertTrue(stateFlow.value.videoEnabled)
        assertEquals(listOf(false, true), videoEnabledCalls)
    }
}
