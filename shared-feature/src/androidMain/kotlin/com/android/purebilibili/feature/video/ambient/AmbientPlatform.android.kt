package com.android.purebilibili.feature.video.ambient

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

internal actual fun blendAmbientGlowBitmaps(
    previousGlow: ImageBitmap,
    currentGlow: ImageBitmap,
    mix: Float,
): ImageBitmap {
    val a = previousGlow.asAndroidBitmap()
    val b = currentGlow.asAndroidBitmap()
    if (a.width != b.width || a.height != b.height) return currentGlow
    val ap = IntArray(a.width * a.height)
    val bp = IntArray(ap.size)
    a.getPixels(ap, 0, a.width, 0, 0, a.width, a.height)
    b.getPixels(bp, 0, b.width, 0, 0, b.width, b.height)
    val clampedMix = mix.coerceIn(0f, 1f)
    for (i in ap.indices) {
        var c = -0x1000000
        for (channel in 0..2) {
            val shift = channel * 8
            val av = ap[i] shr shift and 255
            val bv = bp[i] shr shift and 255
            c = c or ((av + (bv - av) * clampedMix).toInt().coerceIn(0, 255) shl shift)
        }
        ap[i] = c
    }
    return Bitmap.createBitmap(ap, a.width, a.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private data class AmbientEdgeRegion(val bounds: Rect, val mask: Shader, val source: Rect)

internal actual class AmbientEdgePainter actual constructor() {
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val matrix = Matrix()
    private val sourceRect = RectF()
    private val destinationRect = RectF()
    private var currentImage: ImageBitmap? = null
    private var previousImage: ImageBitmap? = null
    private var currentShader: BitmapShader? = null
    private var previousShader: BitmapShader? = null
    private var maskVideo: Rect? = null
    private var maskSpread: AmbientGlowInsets? = null
    private var maskFullscreen = false
    private var masks: List<AmbientEdgeRegion> = emptyList()

    actual fun clearImages() {
        currentImage = null
        previousImage = null
        currentShader = null
        previousShader = null
        imagePaint.shader = null
    }

    actual fun draw(
        drawScope: DrawScope,
        viewport: Rect,
        video: Rect,
        spread: AmbientGlowInsets,
        fullscreen: Boolean,
        current: AmbientRenderFrame,
        previous: AmbientRenderFrame?,
        progress: Float,
        opacity: Float,
    ) {
        if (opacity <= 0f || video.width <= 0f || video.height <= 0f) return
        if (currentImage !== current.glow) {
            currentImage = current.glow
            currentShader = BitmapShader(current.glow.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        if (previousImage !== previous?.glow) {
            previousImage = previous?.glow
            previousShader = previous?.glow?.let { BitmapShader(it.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        }
        fun position(shader: BitmapShader?, image: ImageBitmap?, region: AmbientEdgeRegion) {
            if (shader == null || image == null) return
            sourceRect.set(
                region.source.left * image.width,
                region.source.top * image.height,
                region.source.right * image.width,
                region.source.bottom * image.height,
            )
            destinationRect.set(region.bounds.left, region.bounds.top, region.bounds.right, region.bounds.bottom)
            matrix.setRectToRect(sourceRect, destinationRect, Matrix.ScaleToFit.FILL)
            shader.setLocalMatrix(matrix)
        }
        if (maskVideo != video || maskSpread != spread || maskFullscreen != fullscreen) {
            maskVideo = video
            maskSpread = spread
            maskFullscreen = fullscreen
            masks = buildMasks(video, spread)
        }
        drawScope.drawIntoCanvas { composeCanvas ->
            val canvas = composeCanvas.nativeCanvas
            masks.forEach { region ->
                val bounds = region.bounds.intersect(viewport)
                if (bounds.width <= 0f || bounds.height <= 0f) return@forEach
                position(currentShader, currentImage, region)
                position(previousShader, previousImage, region)
                val checkpoint = canvas.saveLayer(bounds.left, bounds.top, bounds.right, bounds.bottom, null)
                try {
                    imagePaint.shader = previousShader ?: currentShader
                    imagePaint.alpha = 255
                    canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, imagePaint)
                    if (previousShader != null && progress > 0f) {
                        imagePaint.shader = currentShader
                        imagePaint.alpha = (progress * 255).toInt().coerceIn(0, 255)
                        canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, imagePaint)
                    }
                    maskPaint.shader = region.mask
                    maskPaint.alpha = (opacity * 255).toInt().coerceIn(0, 255)
                    canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.bottom, maskPaint)
                } finally {
                    canvas.restoreToCount(checkpoint)
                }
            }
        }
    }

    private fun buildMasks(video: Rect, spread: AmbientGlowInsets): List<AmbientEdgeRegion> {
        val white = android.graphics.Color.WHITE
        val clear = android.graphics.Color.TRANSPARENT
        val colors = intArrayOf(white, 0xf5ffffff.toInt(), 0xa0ffffff.toInt(), clear)
        val stops = floatArrayOf(0f, 0.45f, 0.8f, 1f)
        val l = video.left; val t = video.top; val r = video.right; val b = video.bottom
        val sl = spread.left; val st = spread.top; val sr = spread.right; val sb = spread.bottom
        return buildList {
            fun edge(bounds: Rect, x0: Float, y0: Float, x1: Float, y1: Float, source: Rect) {
                if (bounds.width <= 0f || bounds.height <= 0f) return
                add(AmbientEdgeRegion(bounds, LinearGradient(x0, y0, x1, y1, colors, stops, Shader.TileMode.CLAMP), source))
            }
            fun corner(bounds: Rect, x: Float, y: Float, radiusX: Float, radiusY: Float, source: Rect) {
                if (radiusX <= 0f || radiusY <= 0f) return
                val shader = RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP)
                shader.setLocalMatrix(Matrix().apply { setScale(radiusX, radiusY); postTranslate(x, y) })
                add(AmbientEdgeRegion(bounds, shader, source))
            }
            edge(Rect(l, t - st, r, t), 0f, t, 0f, t - st, Rect(0.22f, 0.10f, 0.78f, 0.22f))
            edge(Rect(l, b, r, b + sb), 0f, b, 0f, b + sb, Rect(0.22f, 0.78f, 0.78f, 0.90f))
            edge(Rect(l - sl, t, l, b), l, 0f, l - sl, 0f, Rect(0.10f, 0.22f, 0.22f, 0.78f))
            edge(Rect(r, t, r + sr, b), r, 0f, r + sr, 0f, Rect(0.78f, 0.22f, 0.90f, 0.78f))
            corner(Rect(l - sl, t - st, l, t), l, t, sl, st, Rect(0.10f, 0.10f, 0.22f, 0.22f))
            corner(Rect(r, t - st, r + sr, t), r, t, sr, st, Rect(0.78f, 0.10f, 0.90f, 0.22f))
            corner(Rect(l - sl, b, l, b + sb), l, b, sl, sb, Rect(0.10f, 0.78f, 0.22f, 0.90f))
            corner(Rect(r, b, r + sr, b + sb), r, b, sr, sb, Rect(0.78f, 0.78f, 0.90f, 0.90f))
        }
    }
}
