package com.android.purebilibili.feature.video.ui.components

import coil3.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect

internal actual object TransparentBoundsCropTransformation : Transformation() {
    override val cacheKey: String = "comment_transparent_bounds_crop_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (input.isOpaque) return input

        var left = input.width
        var top = input.height
        var right = -1
        var bottom = -1
        for (y in 0 until input.height) {
            for (x in 0 until input.width) {
                if ((input.getColor(x, y) ushr 24) > 4) {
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
        if (cropWidth == input.width && cropHeight == input.height) {
            return input
        }
        val cropped = Bitmap().apply { allocN32Pixels(cropWidth, cropHeight) }
        val sourceImage = Image.makeFromBitmap(input)
        Canvas(cropped).drawImageRect(
            sourceImage,
            Rect.makeXYWH(left.toFloat(), top.toFloat(), cropWidth.toFloat(), cropHeight.toFloat()),
            Rect.makeWH(cropWidth.toFloat(), cropHeight.toFloat()),
        )
        return cropped
    }
}
