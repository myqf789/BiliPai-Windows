package com.android.purebilibili.feature.audio.library

import androidx.compose.runtime.Immutable
import com.android.purebilibili.data.model.response.FavFolderSource
import com.android.purebilibili.feature.video.player.PlaylistItem

@Immutable
data class ListenVideoTrack(
    val bvid: String,
    val cid: Long,
    val title: String,
    val coverUrl: String,
    val durationMs: Long,
    val artistId: Long,
    val artistName: String,
    val artistAvatarUrl: String
)

@Immutable
data class ListenVideoPlaylist(
    val mediaId: Long,
    val title: String,
    val coverUrl: String,
    val trackCount: Int,
    val source: FavFolderSource
)

@Immutable
data class ListenVideoAlbum(
    val seasonId: Long,
    val ownerMid: Long,
    val title: String,
    val coverUrl: String,
    val trackCount: Int,
    val artistName: String
)

@Immutable
data class ListenVideoArtist(
    val mid: Long,
    val name: String,
    val avatarUrl: String,
    val tracks: List<ListenVideoTrack>
)

@Immutable
data class ListenVideoPlaybackSelection(
    val items: List<PlaylistItem>,
    val startIndex: Int
)

enum class ListenVideoSection {
    PLAYLISTS,
    ALBUMS,
    ARTISTS
}
