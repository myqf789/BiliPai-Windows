package com.android.purebilibili.feature.dynamic.components

internal expect fun originalImageMimeTypeFromPath(filePath: String): String

internal fun originalImageExtension(mimeType: String): String = when (mimeType) {
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    "image/avif" -> "avif"
    "image/heif", "image/heic" -> "heic"
    "image/bmp", "image/x-ms-bmp" -> "bmp"
    else -> error("不支持的图片格式：$mimeType")
}
