package com.android.purebilibili.feature.dynamic.components

import java.io.File
import javax.imageio.ImageIO

internal actual fun originalImageMimeTypeFromPath(filePath: String): String {
    val file = File(filePath)
    ImageIO.createImageInputStream(file)?.use { iis ->
        val readers = ImageIO.getImageReaders(iis)
        if (readers.hasNext()) {
            val reader = readers.next()
            try {
                val format = reader.formatName.lowercase()
                return when (format) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "gif" -> "image/gif"
                    "webp" -> "image/webp"
                    "bmp" -> "image/bmp"
                    else -> "image/$format"
                }
            } finally {
                reader.dispose()
            }
        }
    }
    val header = ByteArray(16)
    val read = file.inputStream().use { it.read(header) }
    if (read >= 12 && String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(header, 8, 4, Charsets.US_ASCII) == "WEBP"
    ) {
        return "image/webp"
    }
    if (read >= 12 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp") {
        val brand = String(header, 8, 4, Charsets.US_ASCII)
        if (brand.startsWith("avif")) return "image/avif"
        if (brand.startsWith("heic") || brand.startsWith("heix") || brand.startsWith("mif1")) {
            return "image/heic"
        }
    }
    error("无法识别图片格式")
}
