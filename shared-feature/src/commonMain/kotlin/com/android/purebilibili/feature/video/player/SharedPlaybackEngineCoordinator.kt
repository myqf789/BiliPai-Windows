package com.android.purebilibili.feature.video.player

import com.android.purebilibili.core.player.Anime4KController
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineAnime4KController
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.danmaku.engine.DanmakuEngine
import com.android.purebilibili.danmaku.engine.DanmakuWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cross-platform playback session coordinator backed by `:core-player` [BiliPlayerEngine],
 * [Anime4KController], and `:danmaku-engine` [DanmakuEngine].
 *
 * Supports Video, Bangumi, Live, Story, Offline playback, Listen mode (`vid=no`/`vo=null` on
 * Desktop), Anime4K shader chain hot-switching, and VideoNote timestamp seeking.
 */
class SharedPlaybackEngineCoordinator(
    val engine: BiliPlayerEngine,
    val anime4KController: Anime4KController = PlayerEngineAnime4KController(engine),
    val danmakuEngine: DanmakuEngine? = null,
) : AutoCloseable {
    private val _listenMode = MutableStateFlow(false)
    val listenMode: StateFlow<Boolean> = _listenMode.asStateFlow()

    val playerState: StateFlow<PlayerEngineState>
        get() = engine.state

    fun load(source: PlaybackMediaSource, playWhenReady: Boolean = true) {
        engine.load(source, playWhenReady = playWhenReady)
        if (_listenMode.value) {
            engine.setVideoEnabled(false)
        }
    }

    /** Switches between video playback and audio-only listen mode (`vid=no`/`vo=null` on Desktop). */
    fun setListenMode(enabled: Boolean) {
        _listenMode.value = enabled
        engine.setVideoEnabled(!enabled)
    }

    /** Applies an Anime4K shader preset chain, or clears shaders when [mode] is [Anime4KPresetMode.OFF]. */
    fun applyAnime4KPreset(mode: Anime4KPresetMode, shaderDir: String) {
        if (mode == Anime4KPresetMode.OFF) {
            anime4KController.clear()
        } else {
            anime4KController.applyPreset(mode, shaderDir)
        }
    }

    /** Applies an explicit resolved list of `.glsl` shader paths (clearing when empty). */
    fun applyAnime4KShaderPaths(paths: List<String>) {
        if (paths.isEmpty()) {
            anime4KController.clear()
        } else {
            anime4KController.applyShaders(paths)
        }
    }

    /** Seeks playback to a `VideoNoteBlock.Timestamp` offset (in seconds). */
    fun seekToNoteTimestamp(seconds: Long) {
        engine.seekTo(seconds.coerceAtLeast(0L) * 1000L)
    }

    fun updateDanmakuWindow(window: DanmakuWindow, currentPositionMs: Long) {
        danmakuEngine?.replaceWindow(window, currentPositionMs)
    }

    override fun close() {
        runCatching { danmakuEngine?.release() }
        runCatching { engine.close() }
    }
}
