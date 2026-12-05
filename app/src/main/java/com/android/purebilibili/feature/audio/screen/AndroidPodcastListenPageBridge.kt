package com.android.purebilibili.feature.audio.screen

import android.view.LayoutInflater
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun EnsureAndroidPodcastListenPageBridge() {
    remember {
        PodcastListenPageBridge.artworkRenderer = { coverUrl, bitmap, modifier, shape, playbackSpeed, isPlaying, reduceMotion, isDarkEnvironment, onClick ->
            MusicArtwork(
                coverUrl = coverUrl,
                bitmap = bitmap,
                modifier = modifier,
                shape = shape,
                rotate = false,
                playbackSpeed = playbackSpeed,
                coverStyle = MusicCoverStyle.APPLE_MUSIC_CARD,
                isPlaying = isPlaying,
                reduceMotion = reduceMotion,
                isDarkEnvironment = isDarkEnvironment,
                onClick = onClick,
            )
        }
        PodcastListenPageBridge.videoSurfaceRenderer = { isCurrentSlot, isLoading, onClick, onVideoSizeChanged, modifier ->
            val player = if (isCurrentSlot && !isLoading) LocalMusicPlaybackPlayer.current else null
            var videoSize by remember(player) { mutableStateOf(player?.videoSize ?: VideoSize.UNKNOWN) }
            var firstFrameRendered by remember(player) {
                mutableStateOf((player?.videoSize?.width ?: 0) > 0 && (player?.videoSize?.height ?: 0) > 0)
            }
            DisposableEffect(player, videoSize, firstFrameRendered) {
                val ready = player != null && videoSize.width > 0 && videoSize.height > 0 && firstFrameRendered
                onVideoSizeChanged(videoSize.width, videoSize.height, ready)
                onDispose {}
            }
            DisposableEffect(player) {
                if (player == null) {
                    onDispose {}
                } else {
                    videoSize = player.videoSize
                    firstFrameRendered = player.videoSize.width > 0 && player.videoSize.height > 0
                    val listener = object : Player.Listener {
                        override fun onVideoSizeChanged(size: VideoSize) {
                            videoSize = size
                            if (size.width > 0 && size.height > 0) firstFrameRendered = true
                        }
                        override fun onRenderedFirstFrame() {
                            firstFrameRendered = true
                        }
                    }
                    player.addListener(listener)
                    onDispose { player.removeListener(listener) }
                }
            }
            if (player != null) {
                val hasVideoFrame = videoSize.width > 0 && videoSize.height > 0 && firstFrameRendered
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.view_player_texture, null, false) as PlayerView).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isClickable = false
                            isFocusable = false
                        }
                    },
                    update = { view ->
                        if (view.player !== player) view.player = player
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        view.alpha = if (hasVideoFrame) 1f else 0f
                    },
                    onRelease = { view ->
                        if (view.player === player) view.player = null
                    },
                    modifier = modifier.clickable(onClick = onClick),
                )
            }
        }
        PodcastListenPageBridge.glassPlayPauseRenderer = { state, onPlayPause, sizeDp, glassEnabled, miuixBackdrop, liquidGlassTuning, isDarkEnvironment ->
            MusicPlayPauseButton(
                state = state,
                onPlayPause = onPlayPause,
                sizeDp = sizeDp,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkEnvironment = isDarkEnvironment,
            )
        }
        true
    }
}
