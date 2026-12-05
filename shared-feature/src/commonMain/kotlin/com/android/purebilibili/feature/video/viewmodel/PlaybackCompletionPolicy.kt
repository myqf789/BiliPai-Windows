package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.store.PlaybackCompletionBehavior

private const val PLAYER_REPEAT_MODE_OFF = 0
private const val PLAYER_REPEAT_MODE_ONE = 1

enum class PlaybackEndAction {
    STOP,
    PLAY_NEXT_IN_PLAYLIST,
    PLAY_NEXT_IN_PLAYLIST_LOOP,
    REPEAT_CURRENT,
    AUTO_CONTINUE,
}

fun shouldSuppressPlaybackCompletionForCommentInteraction(
    commentInteractionActive: Boolean,
): Boolean = commentInteractionActive

fun shouldStopAfterCurrentPlayback(
    armedIdentity: Pair<String, Long>?,
    currentBvid: String,
    currentCid: Long,
): Boolean = armedIdentity != null && armedIdentity == (currentBvid to currentCid)

fun resolvePlaybackEndAction(
    behavior: PlaybackCompletionBehavior,
    autoPlayEnabled: Boolean,
    isExternalPlaylist: Boolean,
    externalPlaylistAutoContinueEnabled: Boolean,
    hasNextPage: Boolean,
    hasNextSeasonEpisode: Boolean,
): PlaybackEndAction {
    return when (behavior) {
        PlaybackCompletionBehavior.STOP_AFTER_CURRENT -> PlaybackEndAction.STOP
        PlaybackCompletionBehavior.PLAY_IN_ORDER -> PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST
        PlaybackCompletionBehavior.REPEAT_ONE -> PlaybackEndAction.REPEAT_CURRENT
        PlaybackCompletionBehavior.LOOP_PLAYLIST -> PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST_LOOP
        PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC -> {
            // 分P与合集先受“分P和合集续播”控制；外部队列边界才读取外部列表开关。
            val shouldAutoContinue = when {
                hasNextPage -> autoPlayEnabled
                hasNextSeasonEpisode -> autoPlayEnabled
                isExternalPlaylist -> externalPlaylistAutoContinueEnabled
                else -> false
            }
            if (shouldAutoContinue) {
                PlaybackEndAction.AUTO_CONTINUE
            } else {
                PlaybackEndAction.STOP
            }
        }
    }
}

/**
 * Maps completion behavior to repeat mode integer (0 = OFF, 1 = ONE, matching Media3 Player.REPEAT_MODE_*).
 */
fun resolvePlaybackCompletionRepeatMode(
    behavior: PlaybackCompletionBehavior,
    isInAudioMode: Boolean = false,
): Int {
    if (isInAudioMode) return PLAYER_REPEAT_MODE_OFF
    return when (behavior) {
        PlaybackCompletionBehavior.REPEAT_ONE -> PLAYER_REPEAT_MODE_ONE
        PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
        PlaybackCompletionBehavior.STOP_AFTER_CURRENT,
        PlaybackCompletionBehavior.PLAY_IN_ORDER,
        PlaybackCompletionBehavior.LOOP_PLAYLIST -> PLAYER_REPEAT_MODE_OFF
    }
}
