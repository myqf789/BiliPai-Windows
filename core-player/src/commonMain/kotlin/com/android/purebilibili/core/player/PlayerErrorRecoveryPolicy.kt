package com.android.purebilibili.core.player

/**
 * Platform-neutral playback error codes aligned with standard Media3 numeric values
 * so Android ExoPlayer callers and Desktop libmpv callers share one recovery policy.
 */
object PlaybackErrorCode {
    const val UNKNOWN = 1000
    const val FAILED_RUNTIME_CHECK = 1004
    const val IO_UNSPECIFIED = 2000
    const val IO_NETWORK_CONNECTION_FAILED = 2001
    const val IO_NETWORK_CONNECTION_TIMEOUT = 2002
    const val IO_BAD_HTTP_STATUS = 2004
    const val IO_FILE_NOT_FOUND = 2005
    const val DECODER_INIT_FAILED = 4001
    const val DECODER_QUERY_FAILED = 4002
    const val DECODING_FAILED = 4003
    const val DECODING_FORMAT_EXCEEDS_CAPABILITIES = 4004
    const val DECODING_FORMAT_UNSUPPORTED = 4005
    const val DECODING_RESOURCES_RECLAIMED = 4006
    const val AUDIO_TRACK_INIT_FAILED = 5001
    const val AUDIO_TRACK_WRITE_FAILED = 5002
}

enum class PlaybackErrorKind {
    NETWORK,
    DECODER,
    AUDIO,
    AUTHENTICATION,
    RESTRICTED,
    SOURCE,
    UNKNOWN,
}

enum class PlayerErrorRecoveryAction {
    FALLBACK_PREMIUM_AUDIO,
    SWITCH_CDN,
    RETRY_NETWORK,
    RETRY_DECODER_FALLBACK,
    RETRY_NON_NETWORK,
    GIVE_UP
}

fun decidePlayerErrorRecovery(
    errorCode: Int,
    hasCdnAlternatives: Boolean,
    retryCount: Int,
    maxRetries: Int,
    cdnSwitchCount: Int,
    maxCdnSwitches: Int,
    isDecoderLikeFailure: Boolean,
    isPremiumAudioFailure: Boolean = false
): PlayerErrorRecoveryAction {
    if (isPremiumAudioFailure) {
        return PlayerErrorRecoveryAction.FALLBACK_PREMIUM_AUDIO
    }
    return if (isNetworkPlaybackError(errorCode)) {
        when {
            hasCdnAlternatives && cdnSwitchCount < maxCdnSwitches -> PlayerErrorRecoveryAction.SWITCH_CDN
            retryCount < maxRetries -> PlayerErrorRecoveryAction.RETRY_NETWORK
            else -> PlayerErrorRecoveryAction.GIVE_UP
        }
    } else {
        when {
            isDecoderLikeFailure && retryCount < 2 -> PlayerErrorRecoveryAction.RETRY_DECODER_FALLBACK
            retryCount < 1 -> PlayerErrorRecoveryAction.RETRY_NON_NETWORK
            else -> PlayerErrorRecoveryAction.GIVE_UP
        }
    }
}

fun decidePlayerErrorRecovery(
    errorKind: PlaybackErrorKind,
    hasCdnAlternatives: Boolean,
    retryCount: Int,
    maxRetries: Int,
    cdnSwitchCount: Int,
    maxCdnSwitches: Int,
    isDecoderLikeFailure: Boolean = errorKind == PlaybackErrorKind.DECODER,
    isPremiumAudioFailure: Boolean = false,
): PlayerErrorRecoveryAction {
    val mappedCode = when (errorKind) {
        PlaybackErrorKind.NETWORK -> PlaybackErrorCode.IO_NETWORK_CONNECTION_FAILED
        PlaybackErrorKind.DECODER -> PlaybackErrorCode.DECODER_INIT_FAILED
        PlaybackErrorKind.AUDIO -> PlaybackErrorCode.AUDIO_TRACK_INIT_FAILED
        PlaybackErrorKind.AUTHENTICATION,
        PlaybackErrorKind.RESTRICTED,
        PlaybackErrorKind.SOURCE,
        PlaybackErrorKind.UNKNOWN,
        -> PlaybackErrorCode.UNKNOWN
    }
    return decidePlayerErrorRecovery(
        errorCode = mappedCode,
        hasCdnAlternatives = hasCdnAlternatives,
        retryCount = retryCount,
        maxRetries = maxRetries,
        cdnSwitchCount = cdnSwitchCount,
        maxCdnSwitches = maxCdnSwitches,
        isDecoderLikeFailure = isDecoderLikeFailure,
        isPremiumAudioFailure = isPremiumAudioFailure,
    )
}

fun isNetworkPlaybackError(errorCode: Int): Boolean {
    return errorCode == PlaybackErrorCode.IO_NETWORK_CONNECTION_FAILED ||
        errorCode == PlaybackErrorCode.IO_NETWORK_CONNECTION_TIMEOUT ||
        errorCode == PlaybackErrorCode.IO_UNSPECIFIED ||
        errorCode == PlaybackErrorCode.IO_BAD_HTTP_STATUS ||
        errorCode == PlaybackErrorCode.IO_FILE_NOT_FOUND
}

fun isNetworkPlaybackError(errorKind: PlaybackErrorKind): Boolean {
    return errorKind == PlaybackErrorKind.NETWORK
}

fun isDecoderErrorCode(errorCode: Int): Boolean {
    return errorCode == PlaybackErrorCode.DECODER_INIT_FAILED ||
        errorCode == PlaybackErrorCode.DECODER_QUERY_FAILED ||
        errorCode == PlaybackErrorCode.DECODING_FAILED ||
        errorCode == PlaybackErrorCode.DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
        errorCode == PlaybackErrorCode.DECODING_FORMAT_UNSUPPORTED ||
        errorCode == PlaybackErrorCode.DECODING_RESOURCES_RECLAIMED
}

fun isDecoderLikeFailure(
    errorMessage: String?,
    causeClassName: String?,
    errorCode: Int = 0,
): Boolean {
    if (isDecoderErrorCode(errorCode)) return true
    val message = errorMessage.orEmpty().lowercase()
    val cause = causeClassName.orEmpty().lowercase()
    return message.contains("decoder") ||
        message.contains("mediacodec") ||
        message.contains("renderer") ||
        message.contains("hwdec") ||
        message.contains("d3d11va") ||
        message.contains("dxva2") ||
        cause.contains("decoder") ||
        cause.contains("mediacodec") ||
        cause.contains("renderer")
}
