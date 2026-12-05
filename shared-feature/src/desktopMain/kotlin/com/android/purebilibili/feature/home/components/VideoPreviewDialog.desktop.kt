package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.sun.jna.Native
import java.awt.Canvas
import java.awt.Color as AwtColor

@Composable
actual fun DisposableVideoPlayer(
    url: String,
    modifier: Modifier,
    onLoadingChanged: (Boolean) -> Unit,
    onPlaybackError: () -> Unit,
    onFirstFrame: () -> Unit,
) {
    val visualWorkActive = rememberVisualWorkActive()
    val currentOnLoadingChanged by rememberUpdatedState(onLoadingChanged)
    val currentOnPlaybackError by rememberUpdatedState(onPlaybackError)
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrame)
    var engine by remember { mutableStateOf<MpvPlayerEngine?>(null) }
    var firstFrameReported by remember(url) { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            engine?.close()
            engine = null
        }
    }

    val playerState = engine?.state?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(engine, url) {
        val mpv = engine ?: return@LaunchedEffect
        firstFrameReported = false
        currentOnLoadingChanged(true)
        mpv.setMute(true)
        mpv.setVolume(0f)
        mpv.load(
            PlaybackMediaSource.Single(
                url = url,
                headers = DefaultPlaybackHeaders.bilibili(),
            ),
            playWhenReady = visualWorkActive,
        )
    }

    LaunchedEffect(engine, visualWorkActive) {
        val mpv = engine ?: return@LaunchedEffect
        if (visualWorkActive) mpv.play() else mpv.pause()
    }

    LaunchedEffect(playerState?.status, playerState?.buffering) {
        val state = playerState ?: return@LaunchedEffect
        when (state.status) {
            PlayerEngineStatus.LOADING, PlayerEngineStatus.BUFFERING -> currentOnLoadingChanged(true)
            PlayerEngineStatus.READY -> {
                currentOnLoadingChanged(state.buffering)
                if (!firstFrameReported) {
                    firstFrameReported = true
                    currentOnFirstFrame()
                }
            }
            PlayerEngineStatus.ENDED -> {
                engine?.seekTo(0L)
                if (visualWorkActive) engine?.play()
            }
            PlayerEngineStatus.FAILED -> {
                currentOnLoadingChanged(false)
                currentOnPlaybackError()
            }
            PlayerEngineStatus.IDLE, PlayerEngineStatus.RELEASED -> Unit
        }
    }

    ReportActiveFoldableSurfaceView(active = true)
    SwingPanel(
        modifier = modifier.fillMaxSize(),
        background = Color.Black,
        factory = {
            object : Canvas() {
                override fun addNotify() {
                    super.addNotify()
                    if (engine == null) {
                        val hwnd = runCatching { Native.getComponentID(this) }.getOrDefault(0L)
                        if (hwnd != 0L) {
                            engine = runCatching { MpvPlayerEngine(initialWindowHandle = hwnd) }.getOrNull()
                        }
                    }
                }
            }.apply {
                background = AwtColor.BLACK
            }
        },
    )
}
