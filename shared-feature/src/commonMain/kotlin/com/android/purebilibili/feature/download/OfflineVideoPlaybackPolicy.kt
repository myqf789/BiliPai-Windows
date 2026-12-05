package com.android.purebilibili.feature.download

import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation

enum class OfflineRequestedOrientationMode {
    Unspecified,
    SensorLandscape,
    Portrait,
    KeepCurrent,
}

private const val PLAYBACK_STATE_ENDED = 4

private fun resolveOfflineFullscreenOrientation(
    fullscreenMode: FullscreenMode,
    isVerticalVideo: Boolean,
): OfflineRequestedOrientationMode = when (fullscreenMode) {
    FullscreenMode.NONE -> OfflineRequestedOrientationMode.KeepCurrent
    FullscreenMode.VERTICAL -> OfflineRequestedOrientationMode.Portrait
    FullscreenMode.HORIZONTAL -> OfflineRequestedOrientationMode.SensorLandscape
    FullscreenMode.AUTO -> {
        if (isVerticalVideo) OfflineRequestedOrientationMode.Portrait
        else OfflineRequestedOrientationMode.SensorLandscape
    }
}

fun resolveOfflineRequestedOrientationMode(
    isFullscreen: Boolean,
    usesInWindowFullscreen: Boolean,
    isPhonePlayerOrientation: Boolean = true,
    fullscreenMode: FullscreenMode = FullscreenMode.AUTO,
    isVerticalVideo: Boolean = false,
    isInMultiWindowMode: Boolean = false,
): OfflineRequestedOrientationMode = when {
    usesInWindowFullscreen -> OfflineRequestedOrientationMode.Unspecified
    !isPhonePlayerOrientation -> when {
        isInMultiWindowMode || !isFullscreen -> OfflineRequestedOrientationMode.Unspecified
        else -> resolveOfflineFullscreenOrientation(fullscreenMode, isVerticalVideo = false)
    }
    !isFullscreen -> OfflineRequestedOrientationMode.Portrait
    else -> resolveOfflineFullscreenOrientation(fullscreenMode, isVerticalVideo = isVerticalVideo)
}

fun resolveOfflineRequestedOrientationMode(
    isFullscreen: Boolean,
    displayContext: AppDisplayContext,
    fullscreenMode: FullscreenMode,
    isVerticalVideo: Boolean,
    isInMultiWindowMode: Boolean = displayContext.isInMultiWindowMode,
): OfflineRequestedOrientationMode = resolveOfflineRequestedOrientationMode(
    isFullscreen = isFullscreen,
    usesInWindowFullscreen = displayContext.usesInWindowFullscreen,
    isPhonePlayerOrientation = shouldUsePhonePlayerOrientation(displayContext),
    fullscreenMode = fullscreenMode,
    isVerticalVideo = isVerticalVideo,
    isInMultiWindowMode = isInMultiWindowMode,
)

fun shouldResumePlaybackAfterOfflineSeek(
    playbackState: Int,
    wasPlayingBeforeSeek: Boolean,
    targetPositionMs: Long,
    durationMs: Long,
): Boolean {
    if (targetPositionMs < 0L) return false
    val cappedDurationMs = durationMs.coerceAtLeast(0L)
    return wasPlayingBeforeSeek || (
        playbackState == PLAYBACK_STATE_ENDED &&
            (cappedDurationMs <= 0L || targetPositionMs < cappedDurationMs)
        )
}

fun shouldResumePlaybackAfterOfflineSeek(
    status: PlayerEngineStatus,
    wasPlayingBeforeSeek: Boolean,
    targetPositionMs: Long,
    durationMs: Long,
): Boolean = shouldResumePlaybackAfterOfflineSeek(
    playbackState = if (status == PlayerEngineStatus.ENDED) PLAYBACK_STATE_ENDED else 0,
    wasPlayingBeforeSeek = wasPlayingBeforeSeek,
    targetPositionMs = targetPositionMs,
    durationMs = durationMs,
)

fun resolveOfflinePersistedPlaybackPosition(
    currentPositionMs: Long,
    durationMs: Long,
): Long {
    val safeCurrent = currentPositionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.coerceAtLeast(0L)
    if (safeDuration > 0L && safeCurrent >= safeDuration - 1_500L) {
        return 0L
    }
    return safeCurrent
}

fun shouldShowOfflineDanmakuControl(
    localSegmentCount: Int,
    isAudioOnly: Boolean,
): Boolean = localSegmentCount > 0 && !isAudioOnly

fun shouldShowOfflineDanmakuLayer(
    localSegmentCount: Int,
    isAudioOnly: Boolean,
    danmakuEnabled: Boolean,
): Boolean = danmakuEnabled && shouldShowOfflineDanmakuControl(
    localSegmentCount = localSegmentCount,
    isAudioOnly = isAudioOnly,
)
