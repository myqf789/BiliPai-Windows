package com.android.purebilibili.feature.video.playback.policy

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import androidx.compose.ui.graphics.asComposeRenderEffect

/** 构造仅衰减 RGB 亮度、保持 Alpha 透明度不变的硬件合成滤镜。 */
fun createDanmakuBrightnessRenderEffect(
    brightnessFactor: Float,
): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val clamped = brightnessFactor.coerceIn(0.4f, 1f)
    if (clamped >= 0.999f) return null
    val matrix = ColorMatrix().apply {
        setScale(clamped, clamped, clamped, 1f)
    }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
}

fun createPlatformDanmakuBrightnessRenderEffect(
    brightnessFactor: Float,
): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val clamped = brightnessFactor.coerceIn(0.4f, 1f)
    if (clamped >= 0.999f) return null
    val matrix = ColorMatrix().apply {
        setScale(clamped, clamped, clamped, 1f)
    }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
}
