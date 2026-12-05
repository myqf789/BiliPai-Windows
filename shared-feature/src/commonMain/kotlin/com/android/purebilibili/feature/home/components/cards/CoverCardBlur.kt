package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.argbBufferToImageBitmap
import kotlin.math.exp
import kotlin.math.roundToInt

private const val CoverSampleLongEdge = 36
private const val KernelRadius = 10
private const val KernelSigma = 3.5

private val gaussianWeights = DoubleArray(KernelRadius + 1) { distance ->
    exp(-(distance * distance) / (2.0 * KernelSigma * KernelSigma))
}

internal fun createBlurredCardImage(
    source: RasterPixelBuffer,
    longEdge: Int = CoverSampleLongEdge,
    backgroundArgb: Int = 0,
): ImageBitmap {
    val srcWidth = source.width.coerceAtLeast(1)
    val srcHeight = source.height.coerceAtLeast(1)
    val scale = longEdge.toFloat() / maxOf(srcWidth, srcHeight).toFloat()
    val width = (srcWidth * scale).roundToInt().coerceAtLeast(1)
    val height = (srcHeight * scale).roundToInt().coerceAtLeast(1)

    val pixels = IntArray(width * height)
    for (y in 0 until height) {
        val srcY = ((y + 0.5f) * srcHeight / height).toInt().coerceIn(0, srcHeight - 1)
        val rowOffset = srcY * srcWidth
        val dstOffset = y * width
        for (x in 0 until width) {
            val srcX = ((x + 0.5f) * srcWidth / width).toInt().coerceIn(0, srcWidth - 1)
            pixels[dstOffset + x] = source.argbPixels[rowOffset + srcX]
        }
    }

    val horizontal = IntArray(pixels.size)
    val blurred = IntArray(pixels.size)
    blurCoverLines(pixels, horizontal, width, height, horizontalPass = true)
    blurCoverLines(horizontal, blurred, width, height, horizontalPass = false)

    val bgAlpha = (backgroundArgb ushr 24) and 0xFF
    if (bgAlpha != 0) {
        val bgR = (backgroundArgb ushr 16) and 0xFF
        val bgG = (backgroundArgb ushr 8) and 0xFF
        val bgB = backgroundArgb and 0xFF
        for (i in blurred.indices) {
            val fg = blurred[i]
            val fgA = (fg ushr 24) and 0xFF
            if (fgA == 255) continue
            if (fgA == 0) {
                blurred[i] = backgroundArgb
            } else {
                val inv = 255 - fgA
                val r = (((fg ushr 16) and 0xFF) * fgA + bgR * inv) / 255
                val g = (((fg ushr 8) and 0xFF) * fgA + bgG * inv) / 255
                val b = ((fg and 0xFF) * fgA + bgB * inv) / 255
                blurred[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }
    return argbBufferToImageBitmap(RasterPixelBuffer(width = width, height = height, argbPixels = blurred))
}

private fun blurCoverLines(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    horizontalPass: Boolean,
) {
    val lineLength = if (horizontalPass) width else height
    val lineCount = if (horizontalPass) height else width
    for (line in 0 until lineCount) {
        for (index in 0 until lineLength) {
            var alphaSum = 0.0
            var redSum = 0.0
            var greenSum = 0.0
            var blueSum = 0.0
            var weightSum = 0.0
            for (offset in -KernelRadius..KernelRadius) {
                val sampleIndex = (index + offset).coerceIn(0, lineLength - 1)
                val pixelIndex = if (horizontalPass) line * width + sampleIndex else sampleIndex * width + line
                val pixel = src[pixelIndex]
                val weight = gaussianWeights[kotlin.math.abs(offset)]
                alphaSum += ((pixel ushr 24) and 0xFF) * weight
                redSum += ((pixel ushr 16) and 0xFF) * weight
                greenSum += ((pixel ushr 8) and 0xFF) * weight
                blueSum += (pixel and 0xFF) * weight
                weightSum += weight
            }
            val dstIndex = if (horizontalPass) line * width + index else index * width + line
            dst[dstIndex] =
                (((alphaSum / weightSum).roundToInt().coerceIn(0, 255)) shl 24) or
                (((redSum / weightSum).roundToInt().coerceIn(0, 255)) shl 16) or
                (((greenSum / weightSum).roundToInt().coerceIn(0, 255)) shl 8) or
                ((blueSum / weightSum).roundToInt().coerceIn(0, 255))
        }
    }
}
