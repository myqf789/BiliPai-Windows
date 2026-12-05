package com.android.purebilibili.feature.video.viewmodel

internal fun VideoPlaybackUiState.Success.toSubjectSnapshot(
    generation: Long
): VideoSubjectSnapshot = VideoSubjectSnapshot(
    bvid = info.bvid,
    cid = info.cid,
    aid = info.aid,
    ownerMid = info.owner.mid,
    title = info.title,
    coverUrl = info.pic,
    durationMs = videoDurationMs,
    isRepost = info.isRepost,
    generation = generation
)

internal fun shouldAdvanceVideoSubjectGeneration(
    previous: VideoSubjectSnapshot?,
    next: VideoPlaybackUiState.Success
): Boolean = previous == null ||
    previous.bvid != next.info.bvid ||
    previous.cid != next.info.cid ||
    previous.aid != next.info.aid
