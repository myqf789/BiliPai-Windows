package com.android.purebilibili.feature.live

import com.android.purebilibili.core.util.prefersTextureVideoSurface

fun shouldBindLivePlayerViewForAudioOnly(
    isAudioOnly: Boolean
): Boolean {
    return !isAudioOnly
}

fun shouldRenderLiveDanmakuOverlayForAudioOnly(
    isDanmakuEnabled: Boolean,
    isAudioOnly: Boolean
): Boolean {
    return isDanmakuEnabled && !isAudioOnly
}

fun shouldUseTextureSurfaceForLivePlayer(
    hasSharedTransitionScope: Boolean,
    hasAnimatedVisibilityScope: Boolean,
    requiresHdrSurfaceOutput: Boolean = false,
    preferCompatibleTextureSurface: Boolean = prefersTextureVideoSurface(),
    hasContainerTransition: Boolean = false,
): Boolean {
    return !requiresHdrSurfaceOutput && (preferCompatibleTextureSurface || hasContainerTransition ||
        (hasSharedTransitionScope && hasAnimatedVisibilityScope))
}
