package com.android.purebilibili.feature.video.viewmodel

import kotlinx.collections.immutable.toImmutableList

internal fun VideoPlaybackUiState.Success.toSupplementSeed(): VideoSupplementSeed =
    VideoSupplementSeed(
        aiSummary = aiSummary,
        videoNoteState = videoNoteState,
        videoTags = videoTags.toImmutableList(),
        onlineCount = onlineCount,
        ownerFollowerCount = ownerFollowerCount,
        ownerVideoCount = ownerVideoCount,
    )
