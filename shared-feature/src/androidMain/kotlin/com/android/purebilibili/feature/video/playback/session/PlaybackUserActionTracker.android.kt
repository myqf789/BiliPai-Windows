package com.android.purebilibili.feature.video.playback.session

import androidx.media3.common.Player
import com.android.purebilibili.core.platform.PlatformTime
import com.android.purebilibili.feature.video.ui.overlay.PlaybackUserActionType
import kotlinx.coroutines.flow.StateFlow

fun PlaybackUserActionTracker.stateFor(player: Player): StateFlow<PendingPlaybackUserAction?> =
    stateFor(player as Any)

fun PlaybackUserActionTracker.recordAction(
    player: Player,
    type: PlaybackUserActionType,
    nowMs: Long = PlatformTime.currentTimeMillis(),
) {
    recordAction(
        player = player as Any,
        playbackState = player.playbackState,
        playWhenReady = player.playWhenReady,
        isPlaying = player.isPlaying,
        currentPositionMs = player.currentPosition,
        type = type,
        nowMs = nowMs,
    )
}

fun PlaybackUserActionTracker.resolveIfResponded(
    player: Player,
    playbackState: Int,
    playWhenReady: Boolean,
    isPlaying: Boolean,
    currentPositionMs: Long,
) {
    resolveIfResponded(
        player = player as Any,
        playbackState = playbackState,
        playWhenReady = playWhenReady,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
    )
}

fun PlaybackUserActionTracker.clear(player: Player) {
    clear(player as Any)
}

fun hasPlayerAlreadyReachedUserIntent(
    player: Player,
    type: PlaybackUserActionType,
): Boolean = hasPlaybackAlreadyReachedUserIntent(
    playbackState = player.playbackState,
    playWhenReady = player.playWhenReady,
    isPlaying = player.isPlaying,
    type = type,
)
