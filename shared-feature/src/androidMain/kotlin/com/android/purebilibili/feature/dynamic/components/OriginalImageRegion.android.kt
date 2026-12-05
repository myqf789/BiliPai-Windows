package com.android.purebilibili.feature.dynamic.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
internal actual class PlatformRegionDecoder actual constructor(filePath: String) {
    private val decoder = checkNotNull(BitmapRegionDecoder.newInstance(filePath, false))
    private val orientation = try {
        ExifInterface(filePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    } catch (_: Exception) {
        1
    }
    private val transform = Matrix().apply {
        val w = decoder.width.toFloat()
        val h = decoder.height.toFloat()
        val values = when (orientation) {
            2 -> floatArrayOf(-1f, 0f, w, 0f, 1f, 0f, 0f, 0f, 1f)
            3 -> floatArrayOf(-1f, 0f, w, 0f, -1f, h, 0f, 0f, 1f)
            4 -> floatArrayOf(1f, 0f, 0f, 0f, -1f, h, 0f, 0f, 1f)
            5 -> floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
            6 -> floatArrayOf(0f, -1f, h, 1f, 0f, 0f, 0f, 0f, 1f)
            7 -> floatArrayOf(0f, -1f, h, -1f, 0f, w, 0f, 0f, 1f)
            8 -> floatArrayOf(0f, 1f, 0f, -1f, 0f, w, 0f, 0f, 1f)
            else -> floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        }
        setValues(values)
    }
    private val inverse = Matrix().also { check(transform.invert(it)) }

    actual val size: IntSize = if (orientation in 5..8) {
        IntSize(decoder.height, decoder.width)
    } else {
        IntSize(decoder.width, decoder.height)
    }

    actual fun decode(request: ImageRegionRequest): ImageBitmap? {
        val bounds = request.bounds
        val raw = RectF(
            bounds.left.toFloat(),
            bounds.top.toFloat(),
            bounds.right.toFloat(),
            bounds.bottom.toFloat(),
        )
        inverse.mapRect(raw)
        val bitmap = decoder.decodeRegion(
            Rect(
                raw.left.roundToInt(),
                raw.top.roundToInt(),
                raw.right.roundToInt(),
                raw.bottom.roundToInt(),
            ),
            BitmapFactory.Options().apply {
                inSampleSize = request.sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: return null
        val oriented = if (orientation in 2..8) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } else {
            bitmap
        }
        return oriented.asImageBitmap()
    }

    actual fun close() = decoder.recycle()
}
