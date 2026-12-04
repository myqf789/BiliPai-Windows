package com.android.purebilibili.feature.login

import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer

/** Decodes supported login and transfer QR payloads without opening scanned URLs. */
object BiliPaiQrDecoder {
    fun decode(bytes: ByteArray, width: Int, height: Int, rotation: Int = 0): String? {
        return decodeRaw(bytes, width, height, rotation)?.takeIf(::isSupportedPayload)
    }

    /** Recognition is separate from validation, so unsupported QR codes can show feedback. */
    internal fun decodeRaw(bytes: ByteArray, width: Int, height: Int, rotation: Int = 0): String? {
        val frame = rotateQrLuminance(bytes, width, height, rotation) ?: return null
        val source = PlanarYUVLuminanceSource(
            frame.bytes, frame.width, frame.height, 0, 0, frame.width, frame.height, false,
        )
        return decodeLuminance(source)
    }

    /** 跨平台 ARGB 像素二维码解码，支持 0/90/180/270 度旋转重试。 */
    fun decodeArgbPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        acceptAny: Boolean = false,
    ): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        for (rotation in intArrayOf(0, 90, 180, 270)) {
            val rotated = rotateArgbPixels(pixels, width, height, rotation)
            val rw = if (rotation == 90 || rotation == 270) height else width
            val rh = if (rotation == 90 || rotation == 270) width else height
            val text = decodeLuminance(RGBLuminanceSource(rw, rh, rotated)) ?: continue
            if (acceptAny || isSupportedPayload(text)) {
                return text
            }
        }
        return null
    }

    fun decodeArgbBuffer(
        buffer: RasterPixelBuffer,
        acceptAny: Boolean = false,
    ): String? = decodeArgbPixels(buffer.argbPixels, buffer.width, buffer.height, acceptAny)

    internal fun isSupportedPayload(text: String): Boolean =
        text.startsWith("bilipai://transfer/") ||
            text.startsWith("bilipai://ext/") ||
            parseBilibiliLoginQr(text) != null

    private fun decodeLuminance(source: LuminanceSource): String? {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true,
        )
        return try {
            MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: ReaderException) {
            try {
                MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source.invert())), hints).text
            } catch (_: ReaderException) {
                null
            }
        }
    }
}

internal fun extractTvAuthCode(raw: String): String? {
    return parseBilibiliLoginQr(raw)?.takeIf { it.type == BilibiliLoginQrType.TV }?.key
}

internal data class QrLuminanceFrame(val bytes: ByteArray, val width: Int, val height: Int)

/** CameraX supplies the clockwise rotation needed to display the sensor frame upright. */
internal fun rotateQrLuminance(bytes: ByteArray, width: Int, height: Int, rotation: Int): QrLuminanceFrame? {
    if (width <= 0 || height <= 0 || width.toLong() * height > bytes.size) return null
    if (rotation !in listOf(0, 90, 180, 270)) return null
    if (rotation == 0) return QrLuminanceFrame(bytes, width, height)
    val rotatedWidth = if (rotation == 180) width else height
    val rotatedHeight = if (rotation == 180) height else width
    val output = ByteArray(width * height)
    for (y in 0 until height) for (x in 0 until width) {
        val index = when (rotation) {
            90 -> x * rotatedWidth + (height - 1 - y)
            180 -> (height - 1 - y) * width + (width - 1 - x)
            else -> (width - 1 - x) * rotatedWidth + y
        }
        output[index] = bytes[y * width + x]
    }
    return QrLuminanceFrame(output, rotatedWidth, rotatedHeight)
}

internal fun rotateArgbPixels(pixels: IntArray, width: Int, height: Int, rotation: Int): IntArray {
    if (rotation == 0) return pixels
    val rotatedWidth = if (rotation == 180) width else height
    val output = IntArray(width * height)
    for (y in 0 until height) for (x in 0 until width) {
        val index = when (rotation) {
            90 -> x * rotatedWidth + (height - 1 - y)
            180 -> (height - 1 - y) * width + (width - 1 - x)
            else -> (width - 1 - x) * rotatedWidth + y
        }
        output[index] = pixels[y * width + x]
    }
    return output
}

/** Power-of-two album sampling with no extra shrink once the image fits the decode budget. */
internal fun resolveQrAlbumSampleSize(width: Int, height: Int, maxDimension: Int): Int? {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return null
    val longest = maxOf(width, height)
    var sample = 1
    while (longest / (sample * 2) >= maxDimension) {
        sample *= 2
    }
    return sample
}
