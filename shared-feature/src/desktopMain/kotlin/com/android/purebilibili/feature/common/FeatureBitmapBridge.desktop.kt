package com.android.purebilibili.feature.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import coil3.BitmapImage
import coil3.Image
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.android.purebilibili.core.platform.PlatformContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.SamplingMode
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

actual fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext = coil3.PlatformContext.INSTANCE

actual fun coilImageToArgbBuffer(image: Image): RasterPixelBuffer? {
    val skiaBmp = (image as? BitmapImage)?.bitmap ?: return null
    val width = skiaBmp.width
    val height = skiaBmp.height
    if (width <= 0 || height <= 0) return null
    val rawBytes = skiaBmp.readPixels(
        ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL),
        width * 4,
    ) ?: return null
    val pixels = IntArray(width * height)
    for (i in pixels.indices) {
        val o = i * 4
        val b = rawBytes[o].toInt() and 0xFF
        val g = rawBytes[o + 1].toInt() and 0xFF
        val r = rawBytes[o + 2].toInt() and 0xFF
        val a = rawBytes[o + 3].toInt() and 0xFF
        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
    }
    return RasterPixelBuffer(width, height, pixels)
}

actual fun argbBufferToImageBitmap(buffer: RasterPixelBuffer): ImageBitmap {
    val bmp = Bitmap()
    bmp.allocN32Pixels(buffer.width, buffer.height, false)
    val bgra = ByteArray(buffer.width * buffer.height * 4)
    for (i in buffer.argbPixels.indices) {
        val c = buffer.argbPixels[i]
        val o = i * 4
        bgra[o] = (c and 0xFF).toByte()
        bgra[o + 1] = ((c ushr 8) and 0xFF).toByte()
        bgra[o + 2] = ((c ushr 16) and 0xFF).toByte()
        bgra[o + 3] = ((c ushr 24) and 0xFF).toByte()
    }
    bmp.installPixels(
        ImageInfo(buffer.width, buffer.height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL),
        bgra,
        buffer.width * 4,
    )
    return org.jetbrains.skia.Image.makeFromBitmap(bmp).toComposeImageBitmap()
}

actual fun decodeImageBytesToArgbBuffer(bytes: ByteArray, maxDimension: Int): RasterPixelBuffer? {
    if (bytes.isEmpty()) return null
    return runCatching {
        val buffered = bytes.inputStream().use { ImageIO.read(it) } ?: return null
        val (targetW, targetH) = scaleDimensionsForMaxEdge(buffered.width, buffered.height, maxDimension)
        val scaled = if (targetW == buffered.width && targetH == buffered.height) {
            buffered
        } else {
            java.awt.image.BufferedImage(targetW, targetH, java.awt.image.BufferedImage.TYPE_INT_ARGB).also { dst ->
                val g = dst.createGraphics()
                g.setRenderingHint(
                    java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR,
                )
                g.drawImage(buffered, 0, 0, targetW, targetH, null)
                g.dispose()
            }
        }
        val pixels = scaled.getRGB(0, 0, targetW, targetH, null, 0, targetW)
        RasterPixelBuffer(targetW, targetH, pixels)
    }.getOrNull()
}

actual fun extractRepresentativeColor(buffer: RasterPixelBuffer): Color? {
    if (buffer.width <= 0 || buffer.height <= 0 || buffer.argbPixels.isEmpty()) return null
    // 量化至 5-bit RGB (32x32x32) 做快速直方图聚类，避免桌面端依赖 Android Palette。
    val counts = HashMap<Int, Int>(256)
    val sumR = HashMap<Int, Long>(256)
    val sumG = HashMap<Int, Long>(256)
    val sumB = HashMap<Int, Long>(256)
    val step = ((buffer.argbPixels.size / 2304).coerceAtLeast(1))
    var idx = 0
    while (idx < buffer.argbPixels.size) {
        val c = buffer.argbPixels[idx]
        idx += step
        val a = (c ushr 24) and 0xFF
        if (a < 128) continue
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        val q = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
        counts[q] = (counts[q] ?: 0) + 1
        sumR[q] = (sumR[q] ?: 0L) + r
        sumG[q] = (sumG[q] ?: 0L) + g
        sumB[q] = (sumB[q] ?: 0L) + b
    }
    if (counts.isEmpty()) return null
    val buckets = counts.entries
        .sortedByDescending { it.value }
        .take(16)
        .map { (q, pop) ->
            val r = ((sumR[q] ?: 0L) / pop).toInt().coerceIn(0, 255)
            val g = ((sumG[q] ?: 0L) / pop).toInt().coerceIn(0, 255)
            val b = ((sumB[q] ?: 0L) / pop).toInt().coerceIn(0, 255)
            ColorSwatchesBucket((0xFF shl 24) or (r shl 16) or (g shl 8) or b, pop)
        }
    return selectRepresentativeSwatchColor(buckets)
}

actual suspend fun loadCoilSampleArgbBuffer(
    context: PlatformContext,
    url: String,
    diskCacheKey: String?,
    sampleWidth: Int,
    sampleHeight: Int,
): RasterPixelBuffer? {
    val builder = ImageRequest.Builder(context.toCoilPlatformContext())
        .data(url)
        .size(sampleWidth, sampleHeight)
        .scale(Scale.FIT)
        .precision(Precision.EXACT)
        .memoryCachePolicy(CachePolicy.DISABLED)
    if (!diskCacheKey.isNullOrBlank()) {
        builder.diskCacheKey(diskCacheKey)
    }
    return executeCoilSoftwareSampleRequest(context, builder.build())
}

actual fun encodeArgbBufferToPngBytes(buffer: RasterPixelBuffer): ByteArray? {
    if (buffer.width <= 0 || buffer.height <= 0) return null
    return runCatching {
        val img = java.awt.image.BufferedImage(buffer.width, buffer.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, buffer.width, buffer.height, buffer.argbPixels, 0, buffer.width)
        ByteArrayOutputStream().use { out ->
            if (ImageIO.write(img, "png", out)) out.toByteArray() else null
        }
    }.getOrNull()
}
