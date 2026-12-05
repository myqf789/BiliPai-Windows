package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

internal actual suspend fun withOriginalImageRegionSource(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
    block: suspend (filePath: String) -> Unit,
) {
    withOriginalImageFile(context, imageUrl, publicContent) { file ->
        val mimeType = originalImageMimeType(file)
        val animatedWebp = mimeType == "image/webp" && isAnimatedWebpFile(file)
        if (mimeType !in setOf("image/jpeg", "image/png", "image/webp") || animatedWebp) {
            return@withOriginalImageFile
        }
        block(file.absolutePath)
    }
}

private fun isAnimatedWebpFile(file: File): Boolean = file.inputStream().use { input ->
    val header = ByteArray(21)
    input.read(header) == header.size &&
        String(header, 12, 4, Charsets.US_ASCII) == "VP8X" &&
        (header[20].toInt() and 2) != 0
}
