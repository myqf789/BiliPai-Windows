package com.android.purebilibili.feature.video.playback.audio

private const val ERROR_CODE_FAILED_RUNTIME_CHECK = 1004
private const val ERROR_CODE_DECODER_INIT_FAILED = 4001
private const val ERROR_CODE_DECODING_FAILED = 4003
private const val ERROR_CODE_AUDIO_TRACK_INIT_FAILED = 5001
private const val ERROR_CODE_AUDIO_TRACK_WRITE_FAILED = 5002

fun isPremiumAudioPlaybackFailure(
    errorCode: Int,
    selectedAudioQuality: Int,
    rendererName: String?,
    rendererSampleMimeType: String?,
): Boolean {
    if (selectedAudioQuality != AUDIO_QUALITY_HI_RES) return false

    val rendererLooksLikeAudio = rendererName.orEmpty().contains("audio", ignoreCase = true) ||
        rendererSampleMimeType.orEmpty().startsWith("audio/", ignoreCase = true)
    if (!rendererLooksLikeAudio) return false

    return errorCode in setOf(
        ERROR_CODE_DECODER_INIT_FAILED,
        ERROR_CODE_DECODING_FAILED,
        ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
        ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
        ERROR_CODE_FAILED_RUNTIME_CHECK,
    )
}
