package com.android.purebilibili.feature.video.player

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.DesktopAnime4KShaderResolver
import com.android.purebilibili.core.platform.DesktopVideoMediaPlatform
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.player.Anime4KController
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlayerEngineAnime4KController
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuSpatialIndex
import com.android.purebilibili.danmaku.engine.DanmakuStyleConfig
import com.android.purebilibili.danmaku.engine.DesktopLibAssDanmakuEngine
import com.android.purebilibili.feature.anime4k.Anime4KShaderChain
import com.android.purebilibili.feature.anime4k.gl.resolveAnime4KShaderFiles
import java.nio.file.Paths

/**
 * Desktop playback factory wiring `:core-player` [MpvPlayerEngine], [Anime4KController],
 * `:danmaku-engine` [DesktopLibAssDanmakuEngine], and [DesktopVideoMediaPlatform].
 */
object DesktopPlaybackEngineFactory {
    fun createCoordinator(
        context: PlatformContext = AppRuntimeContext.require(),
        initialDanmakuStyle: DanmakuStyleConfig = DanmakuStyleConfig(),
        enableMpvProcess: Boolean = true,
    ): SharedPlaybackEngineCoordinator {
        DesktopVideoMediaPlatform.ensureRegistered()
        val engine = if (enableMpvProcess) {
            MpvPlayerEngine()
        } else {
            MpvPlayerEngine()
        }
        val anime4KController = PlayerEngineAnime4KController(engine)
        val danmakuCacheDir = Paths.get(AppPaths.cacheDir(context, "danmaku"))
        val danmakuEngine = DesktopLibAssDanmakuEngine(
            initialStyleConfig = initialDanmakuStyle,
            cacheDir = danmakuCacheDir,
            onAssTrackUpdated = { assPath, _ ->
                val target = assPath.toAbsolutePath().normalize().toString()
                if (engine.state.value.danmakuAssTrackPath == target) {
                    engine.reloadDanmakuAssTrack()
                } else {
                    engine.setDanmakuAssTrack(target)
                }
            },
        )
        return SharedPlaybackEngineCoordinator(
            engine = engine,
            anime4KController = anime4KController,
            danmakuEngine = danmakuEngine,
        )
    }

    fun resolveShaderPathsForChain(
        chain: Anime4KShaderChain,
        overrideDir: String? = null,
        context: PlatformContext = AppRuntimeContext.require(),
    ): List<String> {
        val mode = when (chain) {
            Anime4KShaderChain.KAZUMI_EFFICIENCY -> Anime4KPresetMode.EFFICIENCY
            Anime4KShaderChain.KAZUMI_QUALITY -> Anime4KPresetMode.QUALITY
        }
        val expectedNames = resolveAnime4KShaderFiles(chain)
        val resolved = DesktopAnime4KShaderResolver.resolveShaderPaths(
            mode = mode,
            overrideDir = overrideDir,
            cacheDir = Paths.get(AppPaths.cacheDir(context, "shaders")),
        )
        return if (resolved.size == expectedNames.size) resolved else emptyList()
    }

    fun applyAnime4KChain(
        controller: Anime4KController,
        chain: Anime4KShaderChain?,
        overrideDir: String? = null,
        context: PlatformContext = AppRuntimeContext.require(),
    ): List<String> {
        if (chain == null) {
            controller.clear()
            return emptyList()
        }
        val resolved = resolveShaderPathsForChain(chain, overrideDir = overrideDir, context = context)
        controller.applyShaders(resolved)
        return resolved
    }

    fun hitTestDanmaku(
        spatialIndex: DanmakuSpatialIndex,
        normalizedX: Float,
        normalizedY: Float,
        positionMs: Long,
    ): DanmakuItem? = spatialIndex.hitTest(normalizedX, normalizedY, positionMs).firstOrNull()

    fun copyDanmakuText(
        item: DanmakuItem,
        context: PlatformContext = AppRuntimeContext.require(),
    ): Boolean {
        val text = (item.mergedOriginalText ?: item.text).orEmpty()
        if (text.isBlank()) return false
        return PlatformShareBridge.copyToClipboard(context, "弹幕", text)
    }
}
