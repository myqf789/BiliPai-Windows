package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.feature.video.state.PlaybackDiagnosticEvent

data class PlaybackRecoveryUpdate(
    val bvid: String,
    val cid: Long,
    val accountScope: String,
    val message: String,
    val finished: Boolean = false,
    val successMessage: String = "已恢复播放",
    val updatedAtMs: Long = monotonicElapsedMs(),
    val steps: List<PlaybackDiagnosticEvent> = listOf(PlaybackDiagnosticEvent(updatedAtMs, message)),
) {
    fun advance(message: String, elapsedMs: Long, finished: Boolean = false): PlaybackRecoveryUpdate =
        copy(
            message = message,
            finished = finished,
            updatedAtMs = elapsedMs,
            steps = steps.takeLast(31) + PlaybackDiagnosticEvent(elapsedMs, message),
        )
}

fun resolveUgcSeasonEpisodeIndex(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long,
): Int {
    if (currentBvid.isBlank()) return -1

    if (currentCid > 0L) {
        val exactIndex = episodes.indexOfFirst { episode ->
            episode.bvid == currentBvid && episode.cid == currentCid
        }
        if (exactIndex >= 0) return exactIndex
    }

    return episodes.indexOfFirst { it.bvid == currentBvid }
}
