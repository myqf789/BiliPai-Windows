package com.android.purebilibili.feature.profile

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Separable triangular kernel for the fusion view's small software buffer. */
internal object ProfileAvatarBitmapBlur {
    fun blur(bitmap: Bitmap, radius: Int) {
        if (radius <= 0) return
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        val horizontal = IntArray(pixels.size)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        pass(pixels, horizontal, width, height, radius, true)
        pass(horizontal, pixels, width, height, radius, false)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun pass(
        source: IntArray,
        target: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean,
    ) {
        val divisor = (radius + 1) * (radius + 1)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                for (offset in -radius..radius) {
                    val sx = if (horizontal) max(0, min(width - 1, x + offset)) else x
                    val sy = if (horizontal) y else max(0, min(height - 1, y + offset))
                    val color = source[sy * width + sx]
                    val weight = radius + 1 - abs(offset)
                    a += (color ushr 24) * weight
                    r += ((color ushr 16) and 255) * weight
                    g += ((color ushr 8) and 255) * weight
                    b += (color and 255) * weight
                }
                target[y * width + x] =
                    ((a / divisor) shl 24) or ((r / divisor) shl 16) or ((g / divisor) shl 8) or (b / divisor)
            }
        }
    }
}
