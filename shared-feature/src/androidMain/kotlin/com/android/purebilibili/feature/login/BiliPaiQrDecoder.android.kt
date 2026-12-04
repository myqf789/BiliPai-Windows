package com.android.purebilibili.feature.login

import android.graphics.Bitmap

/** Android Bitmap 扩展：提取 ARGB 像素并委派给跨平台 [BiliPaiQrDecoder.decodeArgbPixels]。 */
fun BiliPaiQrDecoder.decodeBitmap(bitmap: Bitmap, acceptAny: Boolean = false): String? {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return decodeArgbPixels(pixels, bitmap.width, bitmap.height, acceptAny)
}
