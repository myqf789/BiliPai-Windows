package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal actual fun formatOverlayPlaybackDurationMs(durationMs: Long): String =
    FormatUtils.formatDuration(durationMs)

internal actual fun formatOverlayPlaybackTimestampMs(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(epochMillis))
