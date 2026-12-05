package com.android.purebilibili.feature.video.ui.overlay

internal expect fun formatOverlayPlaybackDurationMs(durationMs: Long): String

internal expect fun formatOverlayPlaybackTimestampMs(epochMillis: Long): String
