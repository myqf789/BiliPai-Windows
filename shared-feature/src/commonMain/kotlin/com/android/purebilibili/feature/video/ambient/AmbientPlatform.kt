package com.android.purebilibili.feature.video.ambient

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope

internal interface AmbientCapturedSample {
    fun readPixels(pixels: IntArray, width: Int, height: Int)
    fun toRawImageBitmap(): ImageBitmap?
    fun createGlowImageBitmap(
        raw: ImageBitmap,
        pixels: IntArray,
        width: Int,
        height: Int,
        crop: AmbientCrop,
        analyzer: AmbientFrameAnalyzer,
    ): ImageBitmap
}

/** Destination ownership remains with the source until the platform callback finishes. */
internal interface AmbientFrameSource {
    suspend fun capture(width: Int, height: Int): AmbientCapturedSample?
    fun release()
    fun boundsInWindow(): Rect? = null
}

internal expect fun blendAmbientGlowBitmaps(
    previousGlow: ImageBitmap,
    currentGlow: ImageBitmap,
    mix: Float,
): ImageBitmap

internal data class AmbientGlowInsets(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        fun uniform(value: Float) = AmbientGlowInsets(value, value, value, value)
    }
}

internal expect class AmbientEdgePainter() {
    fun clearImages()
    fun draw(
        drawScope: DrawScope,
        viewport: Rect,
        video: Rect,
        spread: AmbientGlowInsets,
        fullscreen: Boolean,
        current: AmbientRenderFrame,
        previous: AmbientRenderFrame?,
        progress: Float,
        opacity: Float,
    )
}
