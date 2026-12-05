package com.android.purebilibili.feature.bangumi

import androidx.compose.runtime.Immutable
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.feature.video.playback.audio.AudioFallbackReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.player.PlaylistItem

fun resolveBangumiPlaybackAuthState(
    hasSessionCookie: Boolean,
    hasAccessToken: Boolean,
    cachedIsVip: Boolean,
    seasonUserVip: Boolean
): Pair<Boolean, Boolean> {
    val isLoggedIn = hasSessionCookie || hasAccessToken
    val isVip = isLoggedIn && (cachedIsVip || seasonUserVip)
    return isLoggedIn to isVip
}

fun shouldRestoreBangumiCachedPlayback(
    requestedSeasonId: Long,
    requestedEpisodeId: Long,
    loadedSeasonId: Long,
    loadedEpisodeId: Long,
    cachedVideoUrl: String?,
    cachedAudioUrl: String?,
    attachedPlayerMediaItemCount: Int
): Boolean {
    return requestedSeasonId == loadedSeasonId &&
        requestedEpisodeId == loadedEpisodeId &&
        cachedVideoUrl?.isNotBlank() == true &&
        cachedAudioUrl?.isNotBlank() == true &&
        attachedPlayerMediaItemCount == 0
}

/**
 * 番剧播放器 UI 状态
 */
sealed class BangumiPlayerState {
    object Loading : BangumiPlayerState()

    @Immutable
    data class Success(
        val seasonDetail: BangumiDetail,
        val currentEpisode: BangumiEpisode,
        val currentEpisodeIndex: Int,
        val playUrl: String?,
        val audioUrl: String?,
        val quality: Int,
        val acceptQuality: List<Int>,
        val acceptDescription: List<String>,
        val cachedDash: Dash? = null,
        val requestedAudioQuality: Int = -1,
        val selectedAudioQuality: Int = -1,
        val availableAudioQualities: List<AudioQualityOption> = emptyList(),
        val audioFallbackReason: AudioFallbackReason? = null,
        val isPreview: Boolean = false,
        val hasPaid: Boolean = false,
        val playbackStatus: Int = 0,
        val playbackErrorMessage: String? = null,
        val isLoggedIn: Boolean = false,
        val isVip: Boolean = false,
        val isLiked: Boolean = false,
        val likeStatusKnown: Boolean = false,
        val coinCount: Int = 0,
        val isFavorited: Boolean? = null,
        val inWatchLater: Boolean? = null,
        val watchLaterBusy: Boolean = false,
        val tripleInProgress: Boolean = false,
        val videoshotData: VideoshotData? = null
    ) : BangumiPlayerState()

    data class Error(
        val message: String,
        val isVipRequired: Boolean = false,
        val isLoginRequired: Boolean = false,
        val canRetry: Boolean = true
    ) : BangumiPlayerState()
}

@Immutable
data class BangumiFavoriteFoldersState(
    val episodeId: Long,
    val aid: Long,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val folders: List<FavFolder> = emptyList(),
    val original: Set<Long> = emptySet(),
    val selected: Set<Long> = emptySet(),
)

data class BangumiExternalPlaylist(
    val playlistItems: List<PlaylistItem>,
    val startIndex: Int
)

fun buildExternalPlaylistFromBangumi(
    detail: BangumiDetail,
    currentEpisodeId: Long
): BangumiExternalPlaylist? {
    val seasonId = detail.seasonId
    val episodes = resolveBangumiPlaybackEpisodes(detail, currentEpisodeId).filter { it.id > 0L }
    if (seasonId <= 0L || episodes.isEmpty()) return null

    val playlistItems = episodes.map { episode ->
        PlaylistItem(
            bvid = episode.bvid,
            title = episode.title.ifBlank { episode.longTitle.ifBlank { "第${episode.id}集" } },
            cover = episode.cover.ifBlank { detail.cover },
            owner = detail.title,
            duration = (episode.duration / 1000L).coerceAtLeast(0L),
            isBangumi = true,
            seasonId = seasonId,
            epId = episode.id
        )
    }

    val startIndex = episodes.indexOfFirst { it.id == currentEpisodeId }
        .takeIf { it >= 0 }
        ?: 0

    return BangumiExternalPlaylist(
        playlistItems = playlistItems,
        startIndex = startIndex
    )
}
