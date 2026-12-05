package com.android.purebilibili.feature.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.palette.graphics.Palette
import coil3.BitmapImage
import coil3.Image
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.size.Precision
import coil3.size.Scale
import com.android.purebilibili.core.platform.PlatformContext
import java.io.ByteArrayOutputStream

actual fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext = this

actual fun coilImageToArgbBuffer(image: Image): RasterPixelBuffer? {
    val bmp = (image as? BitmapImage)?.bitmap ?: return null
    if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    return RasterPixelBuffer(bmp.width, bmp.height, pixels)
}

actual fun argbBufferToImageBitmap(buffer: RasterPixelBuffer): ImageBitmap {
    val bmp = Bitmap.createBitmap(buffer.argbPixels, buffer.width, buffer.height, Bitmap.Config.ARGB_8888)
    return bmp.asImageBitmap()
}

actual fun decodeImageBytesToArgbBuffer(bytes: ByteArray, maxDimension: Int): RasterPixelBuffer? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    if (maxDimension > 0) {
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }
    }
    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        },
    ) ?: return null
    return try {
        val (targetW, targetH) = scaleDimensionsForMaxEdge(decoded.width, decoded.height, maxDimension)
        val normalized = if (targetW == decoded.width && targetH == decoded.height) {
            decoded
        } else {
            val scaled = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            Canvas(scaled).drawBitmap(
                decoded,
                Rect(0, 0, decoded.width, decoded.height),
                Rect(0, 0, targetW, targetH),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
            scaled
        }
        try {
            val pixels = IntArray(normalized.width * normalized.height)
            normalized.getPixels(pixels, 0, normalized.width, 0, 0, normalized.width, normalized.height)
            RasterPixelBuffer(normalized.width, normalized.height, pixels)
        } finally {
            if (normalized !== decoded) normalized.recycle()
        }
    } finally {
        decoded.recycle()
    }
}

actual fun extractRepresentativeColor(buffer: RasterPixelBuffer): Color? {
    if (buffer.width <= 0 || buffer.height <= 0 || buffer.argbPixels.isEmpty()) return null
    val bmp = Bitmap.createBitmap(buffer.argbPixels, buffer.width, buffer.height, Bitmap.Config.ARGB_8888)
    return try {
        val palette = Palette.from(bmp)
            .resizeBitmapArea(48 * 48)
            .maximumColorCount(16)
            .clearFilters()
            .generate()
        val buckets = palette.swatches.map { ColorSwatchesBucket(it.rgb, it.population) }
        selectRepresentativeSwatchColor(buckets)
    } catch (_: Throwable) {
        null
    } finally {
        bmp.recycle()
    }
}

actual suspend fun loadCoilSampleArgbBuffer(
    context: PlatformContext,
    url: String,
    diskCacheKey: String?,
    sampleWidth: Int,
    sampleHeight: Int,
): RasterPixelBuffer? {
    val builder = ImageRequest.Builder(context.applicationContext)
        .data(url)
        .size(sampleWidth, sampleHeight)
        .scale(Scale.FIT)
        .precision(Precision.EXACT)
        .allowHardware(false)
        .allowRgb565(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
    if (!diskCacheKey.isNullOrBlank()) {
        builder.diskCacheKey(diskCacheKey)
    }
    val loader = coil3.SingletonImageLoader.get(context.applicationContext)
    val result = loader.execute(builder.build()) as? coil3.request.SuccessResult ?: return null
    val bmp = (result.image as? BitmapImage)?.bitmap ?: return null
    return try {
        coilImageToArgbBuffer(result.image)
    } finally {
        bmp.recycle()
    }
}

actual fun encodeArgbBufferToPngBytes(buffer: RasterPixelBuffer): ByteArray? {
    if (buffer.width <= 0 || buffer.height <= 0) return null
    val bmp = Bitmap.createBitmap(buffer.argbPixels, buffer.width, buffer.height, Bitmap.Config.ARGB_8888)
    return try {
        ByteArrayOutputStream().use { out ->
            if (bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) out.toByteArray() else null
        }
    } finally {
        bmp.recycle()
    }
}
