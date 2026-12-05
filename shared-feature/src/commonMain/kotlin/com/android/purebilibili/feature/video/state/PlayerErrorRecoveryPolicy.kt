package com.android.purebilibili.feature.video.state

typealias PlayerErrorRecoveryAction = com.android.purebilibili.core.player.PlayerErrorRecoveryAction

fun decidePlayerErrorRecovery(
    errorCode: Int,
    hasCdnAlternatives: Boolean,
    retryCount: Int,
    maxRetries: Int,
    cdnSwitchCount: Int,
    maxCdnSwitches: Int,
    isDecoderLikeFailure: Boolean,
    isPremiumAudioFailure: Boolean = false,
) = com.android.purebilibili.core.player.decidePlayerErrorRecovery(
    errorCode,
    hasCdnAlternatives,
    retryCount,
    maxRetries,
    cdnSwitchCount,
    maxCdnSwitches,
    isDecoderLikeFailure,
    isPremiumAudioFailure,
)

fun isNetworkPlaybackError(errorCode: Int) =
    com.android.purebilibili.core.player.isNetworkPlaybackError(errorCode)

fun isDecoderLikeFailure(
    errorMessage: String?,
    causeClassName: String?,
    errorCode: Int = 0,
) = com.android.purebilibili.core.player.isDecoderLikeFailure(
    errorMessage,
    causeClassName,
    errorCode,
)
