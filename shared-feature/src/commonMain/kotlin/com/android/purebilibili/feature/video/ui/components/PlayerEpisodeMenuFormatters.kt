package com.android.purebilibili.feature.video.ui.components

internal expect fun formatEpisodeDurationSeconds(durationSeconds: Int): String

internal expect fun formatEpisodeStatCount(count: Long): String

internal expect fun formatEpisodePubdateTimestamp(pubdateSeconds: Long): String
