package com.android.purebilibili.core.player

private const val AUDIO_FLAC_MIME_TYPE = "audio/flac"

const val HI_RES_FLAC_MIN_CODEC_INPUT_SIZE_BYTES = 1024 * 1024

fun resolveHiResCodecMaxInputSize(
    defaultMaxInputSize: Int,
    sampleMimeTypes: List<String?>,
): Int {
    val containsFlac = sampleMimeTypes.any { mimeType ->
        mimeType.equals(AUDIO_FLAC_MIME_TYPE, ignoreCase = true)
    }
    return if (containsFlac) {
        maxOf(defaultMaxInputSize, HI_RES_FLAC_MIN_CODEC_INPUT_SIZE_BYTES)
    } else {
        defaultMaxInputSize
    }
}
