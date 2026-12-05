package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.sun.jna.Native
import java.awt.Canvas
import java.awt.Color as AwtColor

@Composable
internal actual fun LivePhotoPlayback(
    videoUrl: String,
    modifier: Modifier,
    isPlaying: Boolean,
    isMuted: Boolean,
    onHandleReady: ((LivePhotoPlaybackHandle?) -> Unit)?,
    onClick: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
) {
    var engine by remember(videoUrl) { mutableStateOf<MpvPlayerEngine?>(null) }
    var failed by remember(videoUrl) { mutableStateOf(false) }

    val activeEngine = engine
    val engineState = activeEngine?.state?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(activeEngine, videoUrl) {
        val mpv = activeEngine ?: return@LaunchedEffect
        failed = false
        mpv.setMute(isMuted)
        mpv.load(
            source = PlaybackMediaSource.Single(
                url = videoUrl,
                headers = DefaultPlaybackHeaders.bilibili(),
            ),
            playWhenReady = isPlaying,
        )
    }

    LaunchedEffect(activeEngine, isPlaying) {
        val mpv = activeEngine ?: return@LaunchedEffect
        if (isPlaying) mpv.play() else mpv.pause()
    }

    LaunchedEffect(activeEngine, isMuted) {
        activeEngine?.setMute(isMuted)
    }

    LaunchedEffect(activeEngine, engineState?.status, isPlaying) {
        val mpv = activeEngine ?: return@LaunchedEffect
        when (engineState?.status) {
            PlayerEngineStatus.ENDED -> if (isPlaying) {
                mpv.seekTo(0L)
                mpv.play()
            }
            PlayerEngineStatus.FAILED -> failed = true
            PlayerEngineStatus.READY,
            PlayerEngineStatus.LOADING,
            PlayerEngineStatus.BUFFERING -> failed = false
            else -> Unit
        }
    }

    DisposableEffect(activeEngine) {
        val mpv = activeEngine
        val handle = mpv?.let {
            object : LivePhotoPlaybackHandle {
                override fun replay() {
                    it.seekTo(0L)
                    it.play()
                }
            }
        }
        onHandleReady?.invoke(handle)
        onDispose {
            onHandleReady?.invoke(null)
            runCatching { mpv?.close() }
        }
    }

    Box(
        modifier = modifier.pointerInput(videoUrl, onClick, onLongPress) {
            detectTapGestures(
                onTap = { onClick?.invoke() },
                onLongPress = { onLongPress?.invoke() },
            )
        },
    ) {
        SwingPanel(
            modifier = Modifier.fillMaxSize(),
            background = Color.Transparent,
            factory = {
                object : Canvas() {
                    override fun addNotify() {
                        super.addNotify()
                        if (engine == null) {
                            val hwnd = runCatching { Native.getComponentID(this) }.getOrDefault(0L)
                            if (hwnd != 0L) {
                                engine = runCatching { MpvPlayerEngine(initialWindowHandle = hwnd) }
                                    .onFailure { err ->
                                        PlatformLog.w("LivePhoto", "Desktop mpv init failed: ${err.message}")
                                        failed = true
                                    }
                                    .getOrNull()
                            } else {
                                failed = true
                            }
                        }
                    }
                }.apply {
                    background = AwtColor.BLACK
                    isFocusable = false
                }
            },
        )
        if (failed) {
            AppTextButton(
                onClick = {
                    val mpv = engine ?: return@AppTextButton
                    failed = false
                    mpv.load(
                        source = PlaybackMediaSource.Single(
                            url = videoUrl,
                            headers = DefaultPlaybackHeaders.bilibili(),
                        ),
                        playWhenReady = true,
                    )
                },
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            ) {
                AppText("实况加载失败 · 点击重试", color = Color.White)
            }
        }
    }
}
