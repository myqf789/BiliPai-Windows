package com.android.purebilibili.feature.anime4k

private const val MEDIA3_COLOR_TRANSFER_ST2084 = 6
private const val MEDIA3_COLOR_TRANSFER_HLG = 7

enum class Anime4KBypassReason {
    NONE,
    DISABLED,
    GL_UNAVAILABLE,
    HDR_OR_DOLBY_VISION,
    PICTURE_IN_PICTURE,
    AUDIO_ONLY,
    HOST_NOT_STARTED,
}

data class Anime4KOutputDecision(
    val shouldUsePipeline: Boolean,
    val bypassReason: Anime4KBypassReason,
)

fun resolveAnime4KOutputDecision(
    pluginEnabled: Boolean,
    glAvailable: Boolean,
    colorTransfer: Int,
    sampleMimeType: String?,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    hostLifecycleStarted: Boolean,
): Anime4KOutputDecision {
    val bypassReason = when {
        !pluginEnabled -> Anime4KBypassReason.DISABLED
        !glAvailable -> Anime4KBypassReason.GL_UNAVAILABLE
        isAnime4kHdrOrDolbyVision(colorTransfer, sampleMimeType) -> Anime4KBypassReason.HDR_OR_DOLBY_VISION
        isInPipMode -> Anime4KBypassReason.PICTURE_IN_PICTURE
        isAudioOnly -> Anime4KBypassReason.AUDIO_ONLY
        !hostLifecycleStarted -> Anime4KBypassReason.HOST_NOT_STARTED
        else -> Anime4KBypassReason.NONE
    }
    return Anime4KOutputDecision(
        shouldUsePipeline = bypassReason == Anime4KBypassReason.NONE,
        bypassReason = bypassReason,
    )
}

fun isAnime4kHdrOrDolbyVision(colorTransfer: Int, sampleMimeType: String?): Boolean {
    return colorTransfer == MEDIA3_COLOR_TRANSFER_ST2084 ||
        colorTransfer == MEDIA3_COLOR_TRANSFER_HLG ||
        sampleMimeType.equals("video/dolby-vision", ignoreCase = true)
}
