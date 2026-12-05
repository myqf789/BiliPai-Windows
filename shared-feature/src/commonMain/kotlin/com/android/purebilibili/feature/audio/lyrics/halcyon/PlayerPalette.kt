package com.android.purebilibili.feature.audio.lyrics.halcyon

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.android.purebilibili.feature.common.RasterPixelBuffer
import kotlin.math.abs

/**
 * Halcyon `PlayerPalette` (cross-platform pixel/bitmap entry points).
 * Cover/lyric surfaces share one palette so page transitions do not flash.
 */
data class PlayerPalette(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val accent: Color,
    val onBackground: Color = Color.White,
    val isLight: Boolean = false,
) {
    companion object {
        private val LightContent = Color(0xFF16181C)

        val Default = PlayerPalette(
            top = Color(0xFF171717),
            middle = Color(0xFF0B0B0D),
            bottom = Color.Black,
            accent = Color(0xFF2F7DFF),
        )

        val LightDefault = PlayerPalette(
            top = Color(0xFFFCFCFD),
            middle = Color(0xFFF1F2F5),
            bottom = Color(0xFFE6E8EC),
            accent = Color(0xFF2F7DFF),
            onBackground = LightContent,
            isLight = true,
        )

        fun from(buffer: RasterPixelBuffer?, light: Boolean = false): PlayerPalette =
            fromCoverBackground(buffer, light)

        fun from(image: ImageBitmap?, light: Boolean = false): PlayerPalette =
            fromCoverBackground(image, light)

        fun pairFrom(buffer: RasterPixelBuffer?, light: Boolean = false): Pair<PlayerPalette, PlayerPalette> {
            val palette = fromCoverBackground(buffer, light)
            return palette to palette
        }

        fun pairFrom(image: ImageBitmap?, light: Boolean = false): Pair<PlayerPalette, PlayerPalette> {
            val palette = fromCoverBackground(image, light)
            return palette to palette
        }

        fun fromCoverBackground(buffer: RasterPixelBuffer?, light: Boolean = false): PlayerPalette {
            val representative = representativeAccent(buffer)
                ?: return if (light) LightDefault else Default
            return fromSeedColor(representative, light = light)
        }

        fun fromCoverBackground(image: ImageBitmap?, light: Boolean = false): PlayerPalette {
            return fromCoverBackground(image?.toRasterPixelBuffer(), light = light)
        }

        fun fromSeedColor(seed: Color, light: Boolean = false): PlayerPalette {
            val accent = seed.toPlayerAccent()
            return if (light) lightPalette(accent) else PlayerPalette(
                top = accent.darken(0.40f),
                middle = accent.darken(0.66f),
                bottom = accent.darken(0.86f),
                accent = accent,
            )
        }

        fun fromLyricBackground(buffer: RasterPixelBuffer?, light: Boolean = false): PlayerPalette {
            val accent = representativeAccent(buffer)?.toPlayerAccent()
                ?: return if (light) LightDefault else Default
            return if (light) lightPalette(accent) else PlayerPalette(
                top = accent.darken(0.42f),
                middle = accent.darken(0.68f),
                bottom = accent.darken(0.88f),
                accent = accent,
            )
        }

        fun fromLyricBackground(image: ImageBitmap?, light: Boolean = false): PlayerPalette {
            return fromLyricBackground(image?.toRasterPixelBuffer(), light = light)
        }

        private fun lightPalette(accent: Color): PlayerPalette = PlayerPalette(
            top = accent.lighten(0.55f),
            middle = accent.lighten(0.72f),
            bottom = accent.lighten(0.86f),
            accent = accent.darken(0.18f),
            onBackground = LightContent,
            isLight = true,
        )

        private fun ImageBitmap.toRasterPixelBuffer(): RasterPixelBuffer? {
            if (width <= 0 || height <= 0) return null
            val pixelMap = toPixelMap()
            return RasterPixelBuffer(width = width, height = height, argbPixels = pixelMap.buffer)
        }

        private fun representativeAccent(buffer: RasterPixelBuffer?): Color? {
            if (buffer == null || buffer.width <= 0 || buffer.height <= 0 || buffer.argbPixels.isEmpty()) return null
            val width = buffer.width
            val height = buffer.height
            val pixels = buffer.argbPixels
            val sampleStep = (minOf(width, height) / 36).coerceAtLeast(1)
            val buckets = linkedMapOf<Int, LongArray>()
            val fallback = LongArray(4)
            val hsv = FloatArray(3)
            var sampled = 0
            var brightNeutral = 0
            var eligible = 0

            var y = 0
            while (y < height) {
                val rowOffset = y * width
                var x = 0
                while (x < width) {
                    val idx = rowOffset + x
                    if (idx < pixels.size) {
                        val pixel = pixels[idx]
                        val alpha = (pixel ushr 24) and 0xFF
                        if (alpha > 24) {
                            val r = (pixel ushr 16) and 0xFF
                            val g = (pixel ushr 8) and 0xFF
                            val b = pixel and 0xFF
                            rgbToHsv(r, g, b, hsv)
                            val saturation = hsv[1]
                            val value = hsv[2]

                            sampled++
                            fallback[0]++
                            fallback[1] += r.toLong()
                            fallback[2] += g.toLong()
                            fallback[3] += b.toLong()
                            if (value > 0.78f && saturation < 0.18f) brightNeutral++

                            if (value > 0.08f && !(value > 0.94f && saturation < 0.20f)) {
                                eligible++
                                val key = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
                                val bucket = buckets.getOrPut(key) { LongArray(4) }
                                bucket[0]++
                                bucket[1] += r.toLong()
                                bucket[2] += g.toLong()
                                bucket[3] += b.toLong()
                            }
                        }
                    }
                    x += sampleStep
                }
                y += sampleStep
            }
            if (fallback[0] == 0L) return null
            if (
                sampled > 0 &&
                brightNeutral.toFloat() / sampled.toFloat() > 0.56f &&
                eligible.toFloat() / sampled.toFloat() < 0.24f
            ) {
                val count = fallback[0].coerceAtLeast(1L)
                return Color(
                    (fallback[1] / count).toInt(),
                    (fallback[2] / count).toInt(),
                    (fallback[3] / count).toInt(),
                )
            }

            val best = buckets.values.maxByOrNull { bucket ->
                val count = bucket[0].coerceAtLeast(1L)
                val r = (bucket[1] / count).toInt()
                val g = (bucket[2] / count).toInt()
                val b = (bucket[3] / count).toInt()
                rgbToHsv(r, g, b, hsv)
                val luminance = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                val balance = 1f - abs(luminance - 0.50f).coerceIn(0f, 0.50f) * 1.25f
                count.toFloat() * (0.55f + hsv[1] * 1.65f) * (0.75f + balance * 0.55f)
            } ?: fallback

            val count = best[0].coerceAtLeast(1L)
            return Color(
                (best[1] / count).toInt(),
                (best[2] / count).toInt(),
                (best[3] / count).toInt(),
            )
        }
    }
}

fun Color.darken(amount: Float): Color = Color(
    red = red * (1f - amount),
    green = green * (1f - amount),
    blue = blue * (1f - amount),
    alpha = 1f,
)

fun Color.lighten(amount: Float): Color = Color(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
    alpha = alpha,
)

fun Color.boosted(): Color {
    val maxChannel = maxOf(red, green, blue).coerceAtLeast(0.01f)
    val scale = (0.86f / maxChannel).coerceIn(1f, 2.4f)
    return Color(
        red = (red * scale).coerceAtMost(1f),
        green = (green * scale).coerceAtMost(1f),
        blue = (blue * scale).coerceAtMost(1f),
        alpha = 1f,
    )
}

private fun Color.toPlayerAccent(): Color {
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    val hsv = FloatArray(3)
    rgbToHsv(r, g, b, hsv)
    if (hsv[1] < 0.12f) return Color(0xFF4D72B8)
    hsv[1] = hsv[1].coerceAtLeast(0.34f)
    hsv[2] = hsv[2].coerceIn(0.46f, 0.88f)
    return Color.hsv(hue = hsv[0], saturation = hsv[1], value = hsv[2])
}

private fun rgbToHsv(r: Int, g: Int, b: Int, outHsv: FloatArray) {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val max = maxOf(rf, gf, bf)
    val min = minOf(rf, gf, bf)
    val delta = max - min
    var hue = 0f
    if (delta > 0f) {
        hue = when (max) {
            rf -> ((gf - bf) / delta) % 6f
            gf -> ((bf - rf) / delta) + 2f
            else -> ((rf - gf) / delta) + 4f
        } * 60f
        if (hue < 0f) hue += 360f
    }
    val saturation = if (max <= 0f) 0f else delta / max
    outHsv[0] = hue
    outHsv[1] = saturation
    outHsv[2] = max
}

val LocalPlayerSurfaceActive = compositionLocalOf { true }
