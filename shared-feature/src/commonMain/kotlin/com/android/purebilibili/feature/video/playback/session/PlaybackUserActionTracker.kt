package com.android.purebilibili.feature.video.playback.session

import com.android.purebilibili.core.platform.PlatformTime
import com.android.purebilibili.core.platform.createWeakIdentityMutableMap
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.store.PlayerSettingsCache
import com.android.purebilibili.feature.video.ui.overlay.PlaybackUserActionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val PLAYER_STATE_BUFFERING = 2
private const val PLAYER_STATE_ENDED = 4

data class PendingPlaybackUserAction(
    val type: PlaybackUserActionType,
    val requestedAtMs: Long,
    val initialPlaybackState: Int,
    val initialPlayWhenReady: Boolean,
    val initialIsPlaying: Boolean,
    val initialPositionMs: Long,
)

fun shouldResumePlaybackAfterUserSeek(
    playWhenReadyBeforeSeek: Boolean,
    playbackStateBeforeSeek: Int,
): Boolean = playWhenReadyBeforeSeek || playbackStateBeforeSeek == PLAYER_STATE_ENDED

fun hasPlaybackUserActionReceivedResponse(
    action: PendingPlaybackUserAction,
    playbackState: Int,
    playWhenReady: Boolean,
    isPlaying: Boolean,
    currentPositionMs: Long,
): Boolean {
    return when (action.type) {
        PlaybackUserActionType.PLAY -> {
            playWhenReady ||
                isPlaying ||
                playbackState == PLAYER_STATE_BUFFERING ||
                playbackState != action.initialPlaybackState
        }

        PlaybackUserActionType.PAUSE -> {
            !playWhenReady ||
                !isPlaying ||
                currentPositionMs != action.initialPositionMs
        }
    }
}

fun hasPlaybackAlreadyReachedUserIntent(
    playbackState: Int,
    playWhenReady: Boolean,
    isPlaying: Boolean,
    type: PlaybackUserActionType,
): Boolean {
    return when (type) {
        PlaybackUserActionType.PLAY -> {
            isPlaying || (playWhenReady && playbackState == PLAYER_STATE_BUFFERING)
        }

        PlaybackUserActionType.PAUSE -> {
            !playWhenReady && !isPlaying
        }
    }
}

internal fun PlayerEngineStatus.toPlaybackStateInt(): Int = when (this) {
    PlayerEngineStatus.IDLE, PlayerEngineStatus.RELEASED, PlayerEngineStatus.FAILED -> 1
    PlayerEngineStatus.LOADING, PlayerEngineStatus.BUFFERING -> PLAYER_STATE_BUFFERING
    PlayerEngineStatus.READY -> 3
    PlayerEngineStatus.ENDED -> PLAYER_STATE_ENDED
}

object PlaybackUserActionTracker {
    private val lock = Any()
    private val pendingActions = createWeakIdentityMutableMap<Any, MutableStateFlow<PendingPlaybackUserAction?>>()

    fun stateFor(player: Any): StateFlow<PendingPlaybackUserAction?> {
        synchronized(lock) {
            return pendingActions.getOrPut(player) { MutableStateFlow(null) }
        }
    }

    fun recordAction(
        player: Any,
        playbackState: Int,
        playWhenReady: Boolean,
        isPlaying: Boolean,
        currentPositionMs: Long,
        type: PlaybackUserActionType,
        nowMs: Long = PlatformTime.currentTimeMillis(),
    ) {
        if (!PlayerSettingsCache.isPlayerDiagnosticLoggingEnabled()) {
            synchronized(lock) {
                pendingActions[player]?.value = null
            }
            return
        }
        synchronized(lock) {
            val state = pendingActions.getOrPut(player) { MutableStateFlow(null) }
            if (hasPlaybackAlreadyReachedUserIntent(playbackState, playWhenReady, isPlaying, type)) {
                state.value = null
                return
            }
            state.value = PendingPlaybackUserAction(
                type = type,
                requestedAtMs = nowMs,
                initialPlaybackState = playbackState,
                initialPlayWhenReady = playWhenReady,
                initialIsPlaying = isPlaying,
                initialPositionMs = currentPositionMs,
            )
        }
    }

    fun recordAction(
        engine: BiliPlayerEngine,
        type: PlaybackUserActionType,
        nowMs: Long = PlatformTime.currentTimeMillis(),
    ) {
        val st = engine.state.value
        recordAction(
            player = engine,
            playbackState = st.status.toPlaybackStateInt(),
            playWhenReady = st.playing,
            isPlaying = st.playing,
            currentPositionMs = st.positionMs,
            type = type,
            nowMs = nowMs,
        )
    }

    fun resolveIfResponded(
        player: Any,
        playbackState: Int,
        playWhenReady: Boolean,
        isPlaying: Boolean,
        currentPositionMs: Long,
    ) {
        if (!PlayerSettingsCache.isPlayerDiagnosticLoggingEnabled()) {
            synchronized(lock) {
                pendingActions[player]?.value = null
            }
            return
        }
        synchronized(lock) {
            val state = pendingActions[player] ?: return
            val current = state.value ?: return
            if (hasPlaybackUserActionReceivedResponse(
                    action = current,
                    playbackState = playbackState,
                    playWhenReady = playWhenReady,
                    isPlaying = isPlaying,
                    currentPositionMs = currentPositionMs,
                )
            ) {
                state.value = null
            }
        }
    }

    fun clear(player: Any) {
        synchronized(lock) {
            pendingActions[player]?.value = null
            pendingActions.remove(player)
        }
    }
}
