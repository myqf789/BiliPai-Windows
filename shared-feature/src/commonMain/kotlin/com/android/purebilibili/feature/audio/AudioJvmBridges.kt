package com.android.purebilibili.feature.audio

internal expect fun audioBuildSizedImageUrl(
    url: String?,
    widthPx: Int,
    heightPx: Int = widthPx,
): String

internal expect fun audioFormatStat(count: Long): String
