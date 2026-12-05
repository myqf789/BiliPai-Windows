@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.danmaku

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.ui.adaptive.DeviceThermalBudgetState
import com.android.purebilibili.danmaku.engine.DanmakuRenderView

fun DanmakuRenderView.configureAsPassiveDanmakuOverlay() {
    // 原生视图不抢触摸；Compose 确认单击后通过 DanmakuManager.captureTap 做命中检测。
    isClickable = false
    isLongClickable = false
    isFocusable = false
    isFocusableInTouchMode = false
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    setRendererTouchable(false)
    setOnTouchListener { _, _ -> false }
}

private fun readPlayerVideoFrameRateHz(player: Player): Float {
    val decoderRate = (player as? ExoPlayer)?.videoFormat?.frameRate ?: 0f
    if (decoderRate.isFinite() && decoderRate > 1f) return decoderRate
    val groups = player.currentTracks.groups
    for (i in 0 until groups.size) {
        val group = groups[i]
        if (group.type != C.TRACK_TYPE_VIDEO || !group.isSelected) continue
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSelected(trackIndex)) continue
            val trackRate = group.getTrackFormat(trackIndex).frameRate
            if (trackRate.isFinite() && trackRate > 1f) return trackRate
        }
    }
    return 0f
}

@Composable
fun rememberPlayerDanmakuTargetFrameRateHz(
    player: Player?,
    isPlaying: Boolean,
): Float {
    val thermalTier by DeviceThermalBudgetState.tierFlow.collectAsStateWithLifecycle()
    var videoFrameRateHz by remember(player) {
        mutableFloatStateOf(player?.let(::readPlayerVideoFrameRateHz) ?: 0f)
    }
    var playbackSpeed by remember(player) {
        mutableFloatStateOf(player?.playbackParameters?.speed ?: 1f)
    }
    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose {}
        videoFrameRateHz = readPlayerVideoFrameRateHz(player)
        playbackSpeed = player.playbackParameters.speed
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                videoFrameRateHz = readPlayerVideoFrameRateHz(player)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val nextRate = readPlayerVideoFrameRateHz(player)
                if (nextRate > 0f) videoFrameRateHz = nextRate
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val nextRate = readPlayerVideoFrameRateHz(player)
                    if (nextRate > 0f) videoFrameRateHz = nextRate
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    return resolveDanmakuTargetFrameRateHz(
        videoFrameRateHz = videoFrameRateHz,
        playbackSpeed = playbackSpeed,
        isPlaying = isPlaying,
        thermalTier = thermalTier,
    )
}
