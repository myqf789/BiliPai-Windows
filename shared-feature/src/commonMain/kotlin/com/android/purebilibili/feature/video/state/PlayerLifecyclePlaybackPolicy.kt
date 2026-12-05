package com.android.purebilibili.feature.video.state

private const val PLAYER_STATE_IDLE = 1
private const val PLAYER_STATE_BUFFERING = 2
private const val PLAYER_STATE_READY = 3
private const val PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST = 1

fun isPlaybackActiveForLifecycle(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean {
    return isPlaying || when (playbackState) {
        PLAYER_STATE_READY,
        PLAYER_STATE_BUFFERING -> playWhenReady
        else -> false
    }
}

fun shouldResumeAfterLifecyclePause(
    wasPlaybackActive: Boolean,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean {
    val currentlyActive = isPlaybackActiveForLifecycle(
        isPlaying = isPlaying,
        playWhenReady = playWhenReady,
        playbackState = playbackState,
    )
    return wasPlaybackActive && !currentlyActive
}

fun shouldRememberResumeIntentForBuffering(
    hasPendingResumeIntent: Boolean,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean {
    return (playbackState == PLAYER_STATE_BUFFERING || playbackState == PLAYER_STATE_IDLE) &&
        (hasPendingResumeIntent || isPlaying || playWhenReady)
}

fun shouldClearResumeIntentForPlayWhenReadyChange(
    playWhenReady: Boolean,
    reason: Int,
): Boolean {
    return !playWhenReady && reason == PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
}

fun shouldAutoResumeAfterBufferingRecovery(
    hasPendingResumeIntent: Boolean,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean {
    return hasPendingResumeIntent &&
        !isPlaying &&
        playbackState == PLAYER_STATE_READY
}

fun shouldRestorePlayerVolumeOnResume(
    shouldResume: Boolean,
    currentVolume: Float,
    shouldEnsureAudible: Boolean = false,
): Boolean {
    return currentVolume <= 0f && (shouldResume || shouldEnsureAudible)
}
