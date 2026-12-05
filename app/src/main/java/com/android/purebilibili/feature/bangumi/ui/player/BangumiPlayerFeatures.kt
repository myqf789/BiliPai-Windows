package com.android.purebilibili.feature.bangumi.ui.player

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
internal fun rememberBangumiSubtitles(bvid: String, cid: Long, player: Player): BangumiSubtitleState {
    var isMuted by remember(player) { mutableStateOf(player.volume == 0f) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVolumeChanged(volume: Float) {
                isMuted = volume == 0f
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return rememberBangumiSubtitles(
        bvid = bvid,
        cid = cid,
        isMuted = isMuted,
    )
}

/** Playback position polling stays in this small subtitle scope rather than the video surface. */
@Composable
internal fun BoxScope.BangumiSubtitleOverlay(
    player: Player,
    state: BangumiSubtitleState,
    controlsVisible: Boolean,
    isFullscreen: Boolean,
    viewportHeightPx: Int,
) {
    if (!state.controls.enabled || state.controls.displayMode == SubtitleDisplayMode.OFF) return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val position by produceState(player.currentPosition, player, lifecycle, state.primaryCues, state.secondaryCues) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                value = player.currentPosition
                delay(if (player.isPlaying) 120L else 500L)
            }
        }
    }
    BangumiSubtitleOverlay(
        positionMs = position,
        state = state,
        controlsVisible = controlsVisible,
        isFullscreen = isFullscreen,
        viewportHeightPx = viewportHeightPx,
    )
}
