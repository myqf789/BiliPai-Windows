package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.ui.wallpaper.WallpaperLuminanceBand
import com.android.purebilibili.core.ui.wallpaper.WallpaperReadabilityProfile
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import com.android.purebilibili.core.ui.wallpaper.resolveWallpaperVisibleSourceRegion
import com.android.purebilibili.feature.common.ColorSwatchesBucket
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.loadCoilSampleArgbBuffer
import com.android.purebilibili.feature.common.selectRepresentativeSwatchColor
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class WallpaperPaletteRequest(
    val uri: String,
    val viewport: IntSize,
    val transform: WallpaperTransform,
    val baseColor: Color,
    val includeBlurredViewport: Boolean = false,
)

data class WallpaperPaletteResult(
    val request: WallpaperPaletteRequest,
    val palette: WallpaperPalette?,
)

internal expect suspend fun resolveWallpaperFileRevision(
    context: PlatformContext,
    uri: String,
): String

object WallpaperPaletteStore {
    private data class CacheKey(
        val uri: String,
        val revision: String,
        val viewport: IntSize,
        val transform: WallpaperTransform,
        val baseColor: Int,
        val includeBlurredViewport: Boolean,
    )

    private const val MAX_CACHE_SIZE = 8
    private val cacheLock = Mutex()
    private val cache = LinkedHashMap<CacheKey, WallpaperPalette>(MAX_CACHE_SIZE + 4, 0.75f, true)

    suspend fun loadWallpaperPalette(
        context: PlatformContext,
        request: WallpaperPaletteRequest,
    ): WallpaperPalette? {
        if (request.uri.isBlank() || request.viewport.width <= 0 || request.viewport.height <= 0) {
            return null
        }
        val appContext = context.appScopeContext()
        val revision = withContext(Dispatchers.IO) {
            resolveWallpaperFileRevision(appContext, request.uri)
        }
        val key = CacheKey(
            uri = request.uri,
            revision = revision,
            viewport = request.viewport,
            transform = request.transform,
            baseColor = request.baseColor.toArgb(),
            includeBlurredViewport = request.includeBlurredViewport,
        )
        cacheLock.withLock {
            cache[key]?.let { return it }
        }
        val sample = loadCoilSampleArgbBuffer(
            context = appContext,
            url = request.uri,
            diskCacheKey = "wallpaper_palette_${request.uri}_$revision",
            sampleWidth = 384,
            sampleHeight = 384,
        ) ?: return null
        val palette = withContext(Dispatchers.Default) {
            extractVisiblePalette(sample = sample, request = request)
        }
        cacheLock.withLock {
            cache[key] = palette
            while (cache.size > MAX_CACHE_SIZE) {
                val eldest = cache.entries.firstOrNull()?.key ?: break
                cache.remove(eldest)
            }
        }
        return palette
    }

    private fun extractVisiblePalette(
        sample: RasterPixelBuffer,
        request: WallpaperPaletteRequest,
    ): WallpaperPalette {
        val visible = resolveWallpaperVisibleSourceRegion(
            viewportWidth = request.viewport.width.toFloat(),
            viewportHeight = request.viewport.height.toFloat(),
            sourceWidth = sample.width.toFloat(),
            sourceHeight = sample.height.toFloat(),
            transform = request.transform,
        )
        val left = floor(visible.left).toInt().coerceIn(0, sample.width - 1)
        val right = ceil(visible.right).toInt().coerceIn(left + 1, sample.width)
        val colors = mutableListOf<Color>()
        val bands = mutableListOf<WallpaperLuminanceBand>()
        val bandCount = 4
        for (index in 0 until bandCount) {
            val top = floor(visible.top + (visible.bottom - visible.top) * index / bandCount)
                .toInt().coerceIn(0, sample.height - 1)
            val bottom = ceil(visible.top + (visible.bottom - visible.top) * (index + 1) / bandCount)
                .toInt().coerceIn(top + 1, sample.height)
            colors += extractRegionRepresentativeColor(
                sample = sample,
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                fallback = request.baseColor,
            )
            bands += extractRegionLuminanceBand(
                sample = sample,
                left = left,
                top = top,
                right = right,
                bottom = bottom,
            )
        }
        val blurredViewport = if (request.includeBlurredViewport) {
            val viewportTop = floor(visible.top).toInt().coerceIn(0, sample.height - 1)
            val viewportBottom = ceil(visible.bottom).toInt().coerceIn(viewportTop + 1, sample.height)
            val cropW = (right - left).coerceAtLeast(1)
            val cropH = (viewportBottom - viewportTop).coerceAtLeast(1)
            val cropped = IntArray(cropW * cropH)
            for (y in 0 until cropH) {
                val srcOffset = (viewportTop + y) * sample.width + left
                sample.argbPixels.copyInto(
                    destination = cropped,
                    destinationOffset = y * cropW,
                    startIndex = srcOffset,
                    endIndex = srcOffset + cropW,
                )
            }
            val cropBuffer = RasterPixelBuffer(width = cropW, height = cropH, argbPixels = cropped)
            val blurred = createBlurredCardImage(
                source = cropBuffer,
                longEdge = 48,
                backgroundArgb = request.baseColor.toArgb(),
            )
            WallpaperBlurSample(
                image = blurred,
                viewport = request.viewport,
                colorBounds = cropBuffer.colorBounds(),
            )
        } else {
            null
        }
        return WallpaperPalette(
            topColor = colors.first(),
            bottomColor = colors.last(),
            dominantColor = colors.getOrElse(1) { colors.first() },
            stops = colors,
            readability = WallpaperReadabilityProfile(bands),
            blurredViewport = blurredViewport,
        )
    }

    private fun extractRegionRepresentativeColor(
        sample: RasterPixelBuffer,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        fallback: Color,
    ): Color {
        val buckets = HashMap<Int, Int>(128)
        val stepX = ((right - left) / 24).coerceAtLeast(1)
        val stepY = ((bottom - top) / 24).coerceAtLeast(1)
        for (y in top until bottom step stepY) {
            val row = y * sample.width
            for (x in left until right step stepX) {
                val pixel = sample.argbPixels[row + x]
                if (((pixel ushr 24) and 0xFF) < 24) continue
                // Quantize 5-bit per channel so nearby shades cluster reliably.
                val quantized = (0xFF shl 24) or
                    (((pixel shr 16) and 0xF8) shl 16) or
                    (((pixel shr 8) and 0xF8) shl 8) or
                    (pixel and 0xF8)
                buckets[quantized] = (buckets[quantized] ?: 0) + 1
            }
        }
        if (buckets.isEmpty()) return fallback
        return selectRepresentativeSwatchColor(
            buckets.entries.map { ColorSwatchesBucket(rgb = it.key, population = it.value) }
        ) ?: fallback
    }

    private fun extractRegionLuminanceBand(
        sample: RasterPixelBuffer,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ): WallpaperLuminanceBand {
        val luminances = mutableListOf<Float>()
        val stepX = ((right - left) / 20).coerceAtLeast(1)
        val stepY = ((bottom - top) / 20).coerceAtLeast(1)
        for (y in top until bottom step stepY) {
            val row = y * sample.width
            for (x in left until right step stepX) {
                val pixel = sample.argbPixels[row + x]
                val r = ((pixel ushr 16) and 0xFF) / 255.0
                val g = ((pixel ushr 8) and 0xFF) / 255.0
                val b = (pixel and 0xFF) / 255.0
                val lum = (0.2126 * r.toLinear() + 0.7152 * g.toLinear() + 0.0722 * b.toLinear()).toFloat()
                luminances += lum.coerceIn(0f, 1f)
            }
        }
        if (luminances.isEmpty()) return WallpaperLuminanceBand(0.5f, 0.5f, 0.5f)
        luminances.sort()
        val low = luminances[((luminances.size - 1) * 0.10f).toInt()]
        val high = luminances[((luminances.size - 1) * 0.90f).toInt()]
        val mean = (luminances.sum() / luminances.size).coerceIn(0f, 1f)
        return WallpaperLuminanceBand(low = low, mean = mean, high = high)
    }

    private fun Double.toLinear(): Double =
        if (this <= 0.04045) this / 12.92 else ((this + 0.055) / 1.055).pow(2.4)

    private fun RasterPixelBuffer.colorBounds(): WallpaperBackdropColorBounds {
        var minRed = 255
        var minGreen = 255
        var minBlue = 255
        var maxRed = 0
        var maxGreen = 0
        var maxBlue = 0
        for (pixel in argbPixels) {
            val red = (pixel ushr 16) and 0xFF
            val green = (pixel ushr 8) and 0xFF
            val blue = pixel and 0xFF
            if (red < minRed) minRed = red
            if (green < minGreen) minGreen = green
            if (blue < minBlue) minBlue = blue
            if (red > maxRed) maxRed = red
            if (green > maxGreen) maxGreen = green
            if (blue > maxBlue) maxBlue = blue
        }
        if (argbPixels.isEmpty()) {
            return WallpaperBackdropColorBounds(Color.Black, Color.White)
        }
        return WallpaperBackdropColorBounds(
            lower = Color(minRed / 255f, minGreen / 255f, minBlue / 255f),
            upper = Color(maxRed / 255f, maxGreen / 255f, maxBlue / 255f),
        )
    }

    fun clearCache() {
        if (cacheLock.tryLock()) {
            try {
                cache.clear()
            } finally {
                cacheLock.unlock()
            }
        }
    }

    fun clear() = clearCache()
}
