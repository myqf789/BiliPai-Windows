package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.util.prefersTextureVideoSurface

private const val ANDROID_R_SDK_INT = 30

fun shouldUseIndependentDanmakuSurface(
    useTextureVideoSurface: Boolean,
    anime4kActive: Boolean,
    capturePlayerPage: Boolean,
    isInPipMode: Boolean,
    sdkInt: Int = platformSdkInt(),
    preferCompatibleTextureSurface: Boolean = prefersTextureVideoSurface(),
    fullscreenAmbientGlowEnabled: Boolean = false,
): Boolean {
    if (sdkInt < ANDROID_R_SDK_INT) return false
    if (useTextureVideoSurface || anime4kActive || capturePlayerPage || isInPipMode ||
        fullscreenAmbientGlowEnabled
    ) return false
    if (preferCompatibleTextureSurface) return false
    return true
}

fun resolveDanmakuTargetFrameRateHz(
    videoFrameRateHz: Float,
    playbackSpeed: Float,
    isPlaying: Boolean,
    thermalTier: DeviceThermalTier,
): Float {
    if (!isPlaying) return 0f
    val safeSpeed = if (playbackSpeed.isFinite() && playbackSpeed > 0f) playbackSpeed else 1f
    val effectiveVideoFps = if (videoFrameRateHz.isFinite() && videoFrameRateHz > 1f) {
        (videoFrameRateHz * safeSpeed).coerceIn(1f, 240f)
    } else {
        0f
    }
    return when (thermalTier) {
        DeviceThermalTier.CRITICAL -> 30f
        DeviceThermalTier.ELEVATED -> if (effectiveVideoFps in 1f..31f) 30f else 60f
        DeviceThermalTier.NORMAL -> if (effectiveVideoFps in 28f..61f) 60f else 0f
    }
}
