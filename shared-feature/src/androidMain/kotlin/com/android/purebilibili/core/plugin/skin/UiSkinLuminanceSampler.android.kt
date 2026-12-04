package com.android.purebilibili.core.plugin.skin

import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.File
import java.util.concurrent.ConcurrentHashMap

actual object UiSkinLuminanceSampler {
    private val cache = ConcurrentHashMap<String, Float>()

    actual fun sampleRegionLuminanceSync(
        filePath: String,
        topFraction: Float,
        bottomFraction: Float,
    ): Float? {
        if (filePath.isBlank()) return null
        val cacheKey = "$filePath|$topFraction|$bottomFraction"
        cache[cacheKey]?.let { return it }

        val file = File(filePath)
        if (!file.isFile) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 16
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeFile(filePath, opts) ?: return null
        return try {
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return null
            val yStart = (h * topFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, h - 1)
            val yEnd = (h * bottomFraction.coerceIn(0f, 1f)).toInt().coerceIn(yStart + 1, h)
            var weightedLumSum = 0.0
            var weightSum = 0.0
            val stepX = maxOf(1, w / 24)
            for (y in yStart until yEnd) {
                for (x in 0 until w step stepX) {
                    val pixel = bmp.getPixel(x, y)
                    val alpha = Color.alpha(pixel) / 255.0
                    if (alpha < 0.15) continue
                    val r = Color.red(pixel) / 255.0
                    val g = Color.green(pixel) / 255.0
                    val b = Color.blue(pixel) / 255.0
                    val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                    weightedLumSum += lum * alpha
                    weightSum += alpha
                }
            }
            if (weightSum <= 0.01) return null
            val result = (weightedLumSum / weightSum).toFloat().coerceIn(0f, 1f)
            if (cache.size > 128) cache.clear()
            cache[cacheKey] = result
            result
        } finally {
            bmp.recycle()
        }
    }
}
