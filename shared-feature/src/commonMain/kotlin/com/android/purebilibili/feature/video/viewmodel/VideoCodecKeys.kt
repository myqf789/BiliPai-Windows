package com.android.purebilibili.feature.video.viewmodel

internal const val AVC_CODEC_KEY = "avc1"
internal const val AV1_CODEC_KEY = "av01"
internal const val HEVC_CODEC_KEY = "hev1"
internal const val DVH1_CODEC_KEY = "dvh1"

internal fun normalizeCodecFamilyKey(codec: String?): String? {
    val normalized = codec?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        normalized.startsWith("dvh1") || normalized.startsWith("dvhe") -> DVH1_CODEC_KEY
        normalized.startsWith("av01") -> AV1_CODEC_KEY
        normalized.startsWith("avc") || normalized.startsWith("h264") -> AVC_CODEC_KEY
        normalized.startsWith("hev") || normalized.startsWith("hvc") -> HEVC_CODEC_KEY
        else -> normalized.substringBefore('.')
    }
}
