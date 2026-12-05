package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.core.player.withDynamicScheduling
import com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.feature.video.state.withCompactPreviewLoadControl

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
actual fun DisposableVideoPlayer(
    url: String,
    modifier: Modifier,
    onLoadingChanged: (Boolean) -> Unit,
    onPlaybackError: () -> Unit,
    onFirstFrame: () -> Unit,
) {
    val context = LocalContext.current
    val visualWorkActive = rememberVisualWorkActive()
    val currentOnLoadingChanged by rememberUpdatedState(onLoadingChanged)
    val currentOnPlaybackError by rememberUpdatedState(onPlaybackError)
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val player = remember(context, url) {
        val upstream = PlaybackHttpDataSourceFactory.create(
            headers = mapOf("Referer" to "https://www.bilibili.com/", "User-Agent" to "Mozilla/5.0"),
        )
        ExoPlayer.Builder(context)
            .withCompactPreviewLoadControl()
            .withDynamicScheduling()
            .setRenderersFactory(
                DefaultRenderersFactory(context).withAppVideoDecoderPreference(context)
            )
            .setMediaSourceFactory(DefaultMediaSourceFactory(upstream))
            .build().withAppVideoDecoderDiagnostics(context).apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                currentOnLoadingChanged(playbackState == Player.STATE_BUFFERING)
            }

            override fun onRenderedFirstFrame() {
                currentOnFirstFrame()
            }

            override fun onPlayerError(error: PlaybackException) {
                currentOnLoadingChanged(false)
                currentOnPlaybackError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player, url) {
        currentOnLoadingChanged(true)
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
    }
    LaunchedEffect(player, visualWorkActive) {
        player.playWhenReady = visualWorkActive
    }
    ReportActiveFoldableSurfaceView(active = true)
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier.fillMaxSize(),
    )
}
