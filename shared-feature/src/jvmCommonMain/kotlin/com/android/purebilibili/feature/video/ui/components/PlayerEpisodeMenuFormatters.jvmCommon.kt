package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.util.FormatUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val EPISODE_PUBDATE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

internal actual fun formatEpisodeDurationSeconds(durationSeconds: Int): String =
    FormatUtils.formatDuration(durationSeconds)

internal actual fun formatEpisodeStatCount(count: Long): String =
    FormatUtils.formatStat(count)

internal actual fun formatEpisodePubdateTimestamp(pubdateSeconds: Long): String =
    Instant.ofEpochSecond(pubdateSeconds)
        .atZone(ZoneId.systemDefault())
        .format(EPISODE_PUBDATE_TIME_FORMATTER)
