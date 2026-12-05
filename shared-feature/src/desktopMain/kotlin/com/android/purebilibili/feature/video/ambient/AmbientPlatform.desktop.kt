package com.android.purebilibili.feature.video.ambient

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import kotlin.math.roundToInt

internal actual fun blendAmbientGlowBitmaps(
    previousGlow: ImageBitmap,
    currentGlow: ImageBitmap,
    mix: Float,
): ImageBitmap {
    val w = previousGlow.width
    val h = previousGlow.height
    if (w != currentGlow.width || h != currentGlow.height || w <= 0 || h <= 0) return currentGlow
    val ap = IntArray(w * h)
    val bp = IntArray(w * h)
    previousGlow.readPixels(ap, 0, 0, w, h)
    currentGlow.readPixels(bp, 0, 0, w, h)
    val clampedMix = mix.coerceIn(0f, 1f)
    val bgra = ByteArray(w * h * 4)
    for (i in ap.indices) {
        val o = i * 4
        bgra[o] = (((ap[i] and 0xFF) + ((bp[i] and 0xFF) - (ap[i] and 0xFF)) * clampedMix).toInt().coerceIn(0, 255)).toByte()
        bgra[o + 1] = ((((ap[i] shr 8) and 0xFF) + (((bp[i] shr 8) and 0xFF) - ((ap[i] shr 8) and 0xFF)) * clampedMix).toInt().coerceIn(0, 255)).toByte()
        bgra[o + 2] = ((((ap[i] shr 16) and 0xFF) + (((bp[i] shr 16) and 0xFF) - ((ap[i] shr 16) and 0xFF)) * clampedMix).toInt().coerceIn(0, 255)).toByte()
        bgra[o + 3] = 0xFF.toByte()
    }
    val bmp = Bitmap()
    bmp.allocN32Pixels(w, h, false)
    bmp.installPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL), bgra, w * 4)
    return bmp.asComposeImageBitmap()
}

private data class DesktopAmbientEdgeRegion(
    val bounds: Rect,
    val brush: Brush,
    val source: Rect,
)

internal actual class AmbientEdgePainter actual constructor() {
    private var maskVideo: Rect? = null
    private var maskSpread: AmbientGlowInsets? = null
    private var maskFullscreen = false
    private var regions: List<DesktopAmbientEdgeRegion> = emptyList()

    actual fun clearImages() {
        maskVideo = null
        maskSpread = null
        regions = emptyList()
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
        if (maskVideo != video || maskSpread != spread || maskFullscreen != fullscreen) {
            maskVideo = video
            maskSpread = spread
            maskFullscreen = fullscreen
            regions = buildRegions(video, spread)
        }
        val paint = androidx.compose.ui.graphics.Paint()
        regions.forEach { region ->
            val bounds = region.bounds.intersect(viewport)
            if (bounds.width <= 0f || bounds.height <= 0f) return@forEach
            with(drawScope) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(bounds, paint)
                    try {
                        val baseGlow = previous?.glow ?: current.glow
                        drawStrippedGlow(baseGlow, region.source, region.bounds, alpha = 1f)
                        if (previous != null && progress > 0f) {
                            drawStrippedGlow(current.glow, region.source, region.bounds, alpha = progress.coerceIn(0f, 1f))
                        }
                        drawRect(
                            brush = region.brush,
                            topLeft = Offset(bounds.left, bounds.top),
                            size = Size(bounds.width, bounds.height),
                            alpha = opacity.coerceIn(0f, 1f),
                            blendMode = BlendMode.DstIn,
                        )
                    } finally {
                        canvas.restore()
                    }
                }
            }
        }
    }

    private fun DrawScope.drawStrippedGlow(
        image: ImageBitmap,
        source: Rect,
        dst: Rect,
        alpha: Float,
    ) {
        val sx = (source.left * image.width).roundToInt().coerceIn(0, (image.width - 1).coerceAtLeast(0))
        val sy = (source.top * image.height).roundToInt().coerceIn(0, (image.height - 1).coerceAtLeast(0))
        val sw = ((source.right - source.left) * image.width).roundToInt().coerceAtLeast(1)
            .coerceAtMost((image.width - sx).coerceAtLeast(1))
        val sh = ((source.bottom - source.top) * image.height).roundToInt().coerceAtLeast(1)
            .coerceAtMost((image.height - sy).coerceAtLeast(1))
        drawImage(
            image = image,
            srcOffset = IntOffset(sx, sy),
            srcSize = IntSize(sw, sh),
            dstOffset = IntOffset(dst.left.roundToInt(), dst.top.roundToInt()),
            dstSize = IntSize(dst.width.roundToInt().coerceAtLeast(1), dst.height.roundToInt().coerceAtLeast(1)),
            alpha = alpha,
        )
    }

    private fun buildRegions(video: Rect, spread: AmbientGlowInsets): List<DesktopAmbientEdgeRegion> {
        val colorStops = arrayOf(
            0.0f to Color.White,
            0.45f to Color(0xF5FFFFFF),
            0.80f to Color(0xA0FFFFFF),
            1.0f to Color.Transparent,
        )
        val l = video.left; val t = video.top; val r = video.right; val b = video.bottom
        val sl = spread.left; val st = spread.top; val sr = spread.right; val sb = spread.bottom
        return buildList {
            fun edge(bounds: Rect, start: Offset, end: Offset, source: Rect) {
                if (bounds.width <= 0f || bounds.height <= 0f) return
                add(DesktopAmbientEdgeRegion(bounds, Brush.linearGradient(*colorStops, start = start, end = end), source))
            }
            fun corner(bounds: Rect, center: Offset, radius: Float, source: Rect) {
                if (bounds.width <= 0f || bounds.height <= 0f || radius <= 0f) return
                add(DesktopAmbientEdgeRegion(bounds, Brush.radialGradient(*colorStops, center = center, radius = radius), source))
            }
            edge(Rect(l, t - st, r, t), Offset(0f, t), Offset(0f, t - st), Rect(0.22f, 0.10f, 0.78f, 0.22f))
            edge(Rect(l, b, r, b + sb), Offset(0f, b), Offset(0f, b + sb), Rect(0.22f, 0.78f, 0.78f, 0.90f))
            edge(Rect(l - sl, t, l, b), Offset(l, 0f), Offset(l - sl, 0f), Rect(0.10f, 0.22f, 0.22f, 0.78f))
            edge(Rect(r, t, r + sr, b), Offset(r, 0f), Offset(r + sr, 0f), Rect(0.78f, 0.22f, 0.90f, 0.78f))
            corner(Rect(l - sl, t - st, l, t), Offset(l, t), maxOf(sl, st), Rect(0.10f, 0.10f, 0.22f, 0.22f))
            corner(Rect(r, t - st, r + sr, t), Offset(r, t), maxOf(sr, st), Rect(0.78f, 0.10f, 0.90f, 0.22f))
            corner(Rect(l - sl, b, l, b + sb), Offset(l, b), maxOf(sl, sb), Rect(0.10f, 0.78f, 0.22f, 0.90f))
            corner(Rect(r, b, r + sr, b + sb), Offset(r, b), maxOf(sr, sb), Rect(0.78f, 0.78f, 0.90f, 0.90f))
        }
    }
}
