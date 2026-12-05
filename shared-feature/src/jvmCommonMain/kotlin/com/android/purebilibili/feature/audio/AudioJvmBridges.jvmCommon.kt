package com.android.purebilibili.feature.audio

import com.android.purebilibili.core.util.FormatUtils

internal actual fun audioBuildSizedImageUrl(
    url: String?,
    widthPx: Int,
    heightPx: Int,
): String = FormatUtils.buildSizedImageUrl(url, width = widthPx, height = heightPx)

internal actual fun audioFormatStat(count: Long): String = FormatUtils.formatStat(count)
