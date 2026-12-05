package com.android.purebilibili.core.ui.wallpaper

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.feature.video.state.withCompactPreviewLoadControl
import kotlin.math.roundToInt

internal fun ensureAndroidVideoWallpaperHookRegistered() {
    if (WallpaperMediaHooks.renderVideoWallpaper == null) {
        WallpaperMediaHooks.renderVideoWallpaper = { request ->
            AndroidExoWallpaperVideoContent(request)
        }
    }
}

@Composable
private fun AndroidExoWallpaperVideoContent(
    request: WallpaperVideoRenderRequest,
) {
    val context = LocalContext.current
    val player = remember(context, request.uri) {
        ExoPlayer.Builder(context)
            .withCompactPreviewLoadControl()
            .withDynamicScheduling()
            .build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
                setMediaItem(MediaItem.fromUri(Uri.parse(request.uri)))
            }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                request.onSourceSize(
                    IntSize(
                        (videoSize.width * videoSize.pixelWidthHeightRatio).roundToInt(),
                        videoSize.height,
                    ),
                )
            }

            override fun onRenderedFirstFrame() {
                request.onLoadState(WallpaperMediaLoadState.READY)
            }

            override fun onPlayerError(error: PlaybackException) {
                request.onLoadState(WallpaperMediaLoadState.ERROR)
            }
        }
        player.addListener(listener)
        player.prepare()
        onDispose {
            request.coordinator?.release(request.lease)
            player.removeListener(listener)
            player.release()
        }
    }
    DisposableEffect(request.coordinator, player, request.lease, request.eligible, request.playbackPriority) {
        val coordinator = request.coordinator
        if (request.eligible && coordinator != null) {
            coordinator.acquire(request.lease, request.playbackPriority) { player.playWhenReady = it }
        } else {
            player.playWhenReady = request.eligible
        }
        onDispose {
            if (coordinator != null) {
                coordinator.release(request.lease)
            } else {
                player.playWhenReady = false
            }
        }
    }
    AndroidView(
        modifier = request.modifier,
        factory = {
            (LayoutInflater.from(it).inflate(R.layout.wallpaper_video, null) as PlayerView).apply {
                useController = false
                resizeMode = if (request.useZoomResizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                this.player = player
                isFocusable = false
                isClickable = false
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        },
        update = { view ->
            view.player = player
            val expectedResizeMode = if (request.useZoomResizeMode) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            if (view.resizeMode != expectedResizeMode) {
                view.resizeMode = expectedResizeMode
            }
        },
        onRelease = { it.player = null },
    )
}
