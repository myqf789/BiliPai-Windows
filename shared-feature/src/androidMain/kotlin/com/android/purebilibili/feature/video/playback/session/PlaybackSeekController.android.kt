package com.android.purebilibili.feature.video.playback.session

import androidx.media3.common.Player
import com.android.purebilibili.core.platform.monotonicElapsedMs

fun startPlaybackSeekInteraction(
    state: PlaybackSeekSessionState,
    player: Player,
    positionMs: Long = state.sliderPositionMs,
    nowMs: Long = monotonicElapsedMs(),
): PlaybackSeekSessionState {
    return startPlaybackSeekInteraction(
        state = state,
        positionMs = positionMs,
        shouldResumePlayback = shouldResumePlaybackAfterUserSeek(
            playWhenReadyBeforeSeek = player.playWhenReady,
            playbackStateBeforeSeek = player.playbackState,
        ),
        nowMs = nowMs,
    )
}

fun commitPlaybackSeekInteraction(
    state: PlaybackSeekSessionState,
    player: Player,
    positionMs: Long,
): PlaybackSeekSessionCommitResult {
    return finishPlaybackSeekInteraction(
        startPlaybackSeekInteraction(
            state = state,
            player = player,
            positionMs = positionMs,
        )
    )
}
