package com.android.purebilibili.feature.live

val livePreferredQualityOptions = listOf(
    30000 to "杜比",
    25000 to "4K 原画",
    20000 to "4K",
    15000 to "2K",
    10000 to "原画",
    400 to "蓝光",
    250 to "超清",
    150 to "高清",
    80 to "流畅",
)

internal expect fun normalizeLiveCdnHost(input: String): Result<String?>

/** 替换服务端地址，保留直播路径与鉴权参数；空值使用返回的原始线路。 */
internal expect fun overrideLiveCdnUrl(source: String, preferredHost: String?): String
