package com.android.purebilibili.feature.video.state

import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal fun VideoPlaybackUiState.playerMetadata(): VideoPlayerMetadata? =
    (this as? VideoPlaybackUiState.Success)?.info?.let {
        VideoPlayerMetadata(it.bvid, it.cid, it.title, it.owner.name, it.pic)
    }

internal fun Flow<VideoPlaybackUiState>.playerMetadataUpdates(): Flow<VideoPlayerMetadata?> =
    map { it.playerMetadata() }.distinctUntilChanged()
