package com.android.purebilibili.core.plugin.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private val LOTTIE_FALLBACK_CACHE = ConcurrentHashMap<String, Color?>()

@Composable
actual fun UiSkinAnimatedAsset(
    path: String,
    modifier: Modifier,
    size: Dp,
    iterations: Int,
    contentDescription: String?,
) {
    if (path.endsWith(".json", ignoreCase = true)) {
        val staticFallbackFile = remember(path) { resolveDesktopLottieSiblingImage(path) }
        if (staticFallbackFile != null) {
            AsyncImage(
                model = staticFallbackFile,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = modifier.size(size),
            )
            return
        }
        val fallbackAccent = MaterialTheme.colorScheme.primary
        val secondaryAccent = MaterialTheme.colorScheme.tertiary
        val parsedAccent = remember(path) { extractLottieDominantAccentColor(path) } ?: fallbackAccent
        Canvas(modifier = modifier.size(size)) {
            val radius = this.size.minDimension * 0.44f
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        parsedAccent.copy(alpha = 0.28f),
                        secondaryAccent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.15f,
                ),
                radius = radius * 1.15f,
                center = center,
            )
            drawCircle(
                color = parsedAccent.copy(alpha = 0.42f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.75.dp.toPx()),
            )
            // Four-point sparkle emblem inside the ring (0 FPS static vector fallback for Lottie JSON)
            val rOuter = radius * 0.54f
            val rInner = radius * 0.18f
            val sparkle = Path().apply {
                moveTo(center.x, center.y - rOuter)
                lineTo(center.x + rInner, center.y - rInner)
                lineTo(center.x + rOuter, center.y)
                lineTo(center.x + rInner, center.y + rInner)
                lineTo(center.x, center.y + rOuter)
                lineTo(center.x - rInner, center.y + rInner)
                lineTo(center.x - rOuter, center.y)
                lineTo(center.x - rInner, center.y - rInner)
                close()
            }
            drawPath(path = sparkle, color = parsedAccent.copy(alpha = 0.88f))
        }
    } else {
        AsyncImage(
            model = File(path),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}

internal fun resolveDesktopLottieSiblingImage(jsonPath: String): File? {
    val file = File(jsonPath)
    val parent = file.parentFile ?: return null
    val baseName = file.nameWithoutExtension.lowercase()
    val candidates = when {
        "progress" in baseName -> listOf(
            "progress_static_icon.png",
            "progress_static_icon.webp",
            "progress_icon.png",
            "progress_drag_icon.png",
        )
        "like" in baseName -> listOf(
            "like_effect_preview.png",
            "like_effect_preview.jpg",
            "like_effect_preview.webp",
            "like_effect.png",
        )
        "loading" in baseName -> listOf(
            "loading_frame.png",
            "loading_frame.webp",
            "loading.png",
            "loading.webp",
        )
        else -> listOf(
            "${file.nameWithoutExtension}.png",
            "${file.nameWithoutExtension}.webp",
            "${file.nameWithoutExtension}_preview.png",
        )
    }
    return candidates
        .asSequence()
        .map { File(parent, it) }
        .firstOrNull { it.isFile && it.length() > 0L }
}

internal fun extractLottieDominantAccentColor(jsonPath: String): Color? {
    LOTTIE_FALLBACK_CACHE[jsonPath]?.let { return it }
    val file = File(jsonPath)
    if (!file.isFile || file.length() > 2 * 1024 * 1024L) return null
    val parsed = runCatching {
        val text = file.readText(Charsets.UTF_8)
        val regex = Regex(""""c":\s*\{\s*"a":\s*0,\s*"k":\s*\[\s*([0-9.]+),\s*([0-9.]+),\s*([0-9.]+)""")
        regex.findAll(text)
            .mapNotNull { m ->
                val r = m.groupValues[1].toFloatOrNull()?.coerceIn(0f, 1f) ?: return@mapNotNull null
                val g = m.groupValues[2].toFloatOrNull()?.coerceIn(0f, 1f) ?: return@mapNotNull null
                val b = m.groupValues[3].toFloatOrNull()?.coerceIn(0f, 1f) ?: return@mapNotNull null
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                if (maxC - minC < 0.14f) return@mapNotNull null
                Color(
                    red = (r * 255f).roundToInt().coerceIn(0, 255),
                    green = (g * 255f).roundToInt().coerceIn(0, 255),
                    blue = (b * 255f).roundToInt().coerceIn(0, 255),
                    alpha = 0xFF,
                )
            }
            .firstOrNull()
    }.getOrNull()
    if (LOTTIE_FALLBACK_CACHE.size > 64) LOTTIE_FALLBACK_CACHE.clear()
    if (parsed != null) LOTTIE_FALLBACK_CACHE[jsonPath] = parsed
    return parsed
}
