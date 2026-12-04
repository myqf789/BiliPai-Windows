package com.android.purebilibili.core.plugin.skin

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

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
        val image = runCatching { ImageIO.read(file) }.getOrNull() ?: return null
        val w = image.width
        val h = image.height
        if (w <= 0 || h <= 0) return null
        val yStart = (h * topFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, h - 1)
        val yEnd = (h * bottomFraction.coerceIn(0f, 1f)).toInt().coerceIn(yStart + 1, h)
        val stepY = maxOf(1, (yEnd - yStart) / 32)
        val stepX = maxOf(1, w / 24)
        var weightedLumSum = 0.0
        var weightSum = 0.0
        for (y in yStart until yEnd step stepY) {
            for (x in 0 until w step stepX) {
                val argb = image.getRGB(x, y)
                val alpha = ((argb ushr 24) and 0xFF) / 255.0
                if (alpha < 0.15) continue
                val r = ((argb ushr 16) and 0xFF) / 255.0
                val g = ((argb ushr 8) and 0xFF) / 255.0
                val b = (argb and 0xFF) / 255.0
                val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                weightedLumSum += lum * alpha
                weightSum += alpha
            }
        }
        if (weightSum <= 0.01) return null
        val result = (weightedLumSum / weightSum).toFloat().coerceIn(0f, 1f)
        if (cache.size > 128) cache.clear()
        cache[cacheKey] = result
        return result
    }
}
