package com.android.purebilibili.feature.dynamic.components

import android.graphics.BitmapFactory

internal actual fun originalImageMimeTypeFromPath(filePath: String): String {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(filePath, options)
    return options.outMimeType?.takeIf { it.startsWith("image/") }
        ?: error("无法识别图片格式")
}
