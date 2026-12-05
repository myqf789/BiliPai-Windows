package com.android.purebilibili.feature.video.ui.components

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

internal actual object TransparentBoundsCropTransformation : Transformation() {
    override val cacheKey: String = "comment_transparent_bounds_crop_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (!input.hasAlpha()) return input

        var left = input.width
        var top = input.height
        var right = -1
        var bottom = -1
        for (y in 0 until input.height) {
            for (x in 0 until input.width) {
                if ((input.getPixel(x, y) ushr 24) > 4) {
                    left = minOf(left, x)
                    top = minOf(top, y)
                    right = maxOf(right, x)
                    bottom = maxOf(bottom, y)
                }
            }
        }
        if (right < left || bottom < top) return input

        val cropWidth = right - left + 1
        val cropHeight = bottom - top + 1
        return if (cropWidth == input.width && cropHeight == input.height) {
            input
        } else {
            Bitmap.createBitmap(input, left, top, cropWidth, cropHeight)
        }
    }
}
