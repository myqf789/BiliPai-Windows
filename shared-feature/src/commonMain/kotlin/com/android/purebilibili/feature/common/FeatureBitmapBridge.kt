package com.android.purebilibili.feature.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import coil3.Image
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.android.purebilibili.core.platform.PlatformContext
import com.materialkolor.hct.Hct
import kotlin.math.abs

/**
 * 跨平台栅格图像与像素桥接层：Android 底层使用 `android.graphics.Bitmap` / `Palette`，
 * Desktop 底层使用 Skia `Bitmap` 与 HCT 量化聚类。
 */
data class RasterPixelBuffer(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray,
)

expect fun coilImageToArgbBuffer(image: Image): RasterPixelBuffer?

expect fun argbBufferToImageBitmap(buffer: RasterPixelBuffer): ImageBitmap

expect fun decodeImageBytesToArgbBuffer(bytes: ByteArray, maxDimension: Int = 0): RasterPixelBuffer?

expect fun extractRepresentativeColor(buffer: RasterPixelBuffer): Color?

expect suspend fun loadCoilSampleArgbBuffer(
    context: PlatformContext,
    url: String,
    diskCacheKey: String? = null,
    sampleWidth: Int = 96,
    sampleHeight: Int = 96,
): RasterPixelBuffer?

expect fun encodeArgbBufferToPngBytes(buffer: RasterPixelBuffer): ByteArray?

expect fun createQrImageBitmap(content: String, sizePx: Int = 512): ImageBitmap?

/** 共享的相近色相面积聚类算法，用于跨平台封面代表色选择。 */
internal data class ColorSwatchesBucket(val rgb: Int, val population: Int)

internal fun selectRepresentativeSwatchColor(buckets: List<ColorSwatchesBucket>): Color? {
    val dominant = buckets.maxByOrNull { it.population } ?: return null
    val minimumColorPopulation = buckets.sumOf { it.population } * 0.20
    var neutral: ColorSwatchesBucket? = null
    val colorful = buckets.mapNotNull { bucket ->
        val color = Hct.fromInt(bucket.rgb)
        if (color.chroma < 12.0) {
            if (bucket.population > (neutral?.population ?: 0)) neutral = bucket
            null
        } else if (color.tone in 12.0..94.0) {
            bucket to color.hue
        } else {
            null
        }
    }
    var best = neutral ?: dominant
    var bestPopulation = 0
    for ((bucket, hue) in colorful) {
        val population = colorful.sumOf { (neighbor, neighborHue) ->
            val distance = abs(hue - neighborHue)
            if (minOf(distance, 360.0 - distance) <= 24.0) neighbor.population else 0
        }
        if (population >= minimumColorPopulation &&
            (population > bestPopulation || (population == bestPopulation && bucket.population > best.population))
        ) {
            best = bucket
            bestPopulation = population
        }
    }
    return Color(best.rgb)
}

internal expect fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext

internal suspend fun executeCoilSoftwareSampleRequest(
    context: PlatformContext,
    request: ImageRequest,
): RasterPixelBuffer? {
    val loader = SingletonImageLoader.get(context.toCoilPlatformContext())
    val result = loader.execute(request) as? SuccessResult ?: return null
    return coilImageToArgbBuffer(result.image)
}

internal fun scaleDimensionsForMaxEdge(width: Int, height: Int, maxDimension: Int): Pair<Int, Int> {
    if (maxDimension <= 0 || width <= 0 || height <= 0) return width to height
    val longest = maxOf(width, height)
    if (longest <= maxDimension) return width to height
    val scale = maxDimension.toFloat() / longest.toFloat()
    return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
}
