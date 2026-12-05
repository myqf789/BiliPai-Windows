package com.android.purebilibili.feature.video.viewmodel

import androidx.compose.runtime.Immutable

/** Stable identity shared with video-scoped state holders without sharing ViewModels. */
@Immutable
data class VideoSubjectSnapshot(
    val bvid: String,
    val cid: Long,
    val aid: Long,
    val ownerMid: Long,
    val title: String,
    val coverUrl: String,
    val durationMs: Long,
    val isRepost: Boolean = false,
    val generation: Long
)
