package com.android.purebilibili.core.theme

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val WIN10_ACCENT_CACHE_TTL_MS = 15_000L

private data class CachedWallpaperSeed(
    val timestampMs: Long,
    val color: Color?,
)

@Volatile
private var cachedWallpaperSeed: CachedWallpaperSeed? = null

actual fun readSystemWallpaperSeed(context: PlatformContext): Color? {
    val now = System.currentTimeMillis()
    cachedWallpaperSeed?.let { cached ->
        if (now - cached.timestampMs < WIN10_ACCENT_CACHE_TTL_MS) {
            return cached.color
        }
    }
    val resolved = probeWindowsDesktopAccentOrWallpaperSeed()
    cachedWallpaperSeed = CachedWallpaperSeed(timestampMs = now, color = resolved)
    return resolved
}

private fun probeWindowsDesktopAccentOrWallpaperSeed(): Color? {
    val osName = System.getProperty("os.name").orEmpty()
    if (!osName.contains("Windows", ignoreCase = true)) return null

    // 1. Prefer Windows 10 DWM AccentColor (stored as ABGR DWORD in HKCU\Software\Microsoft\Windows\DWM)
    queryWindowsRegistry(
        key = "HKCU\\Software\\Microsoft\\Windows\\DWM",
        valueName = "AccentColor",
    )?.let { raw ->
        parseWindowsRegistryAbgrColor(raw, "AccentColor")?.let { return it }
    }

    // 2. Fallback to DWM ColorizationColor (stored as ARGB DWORD)
    queryWindowsRegistry(
        key = "HKCU\\Software\\Microsoft\\Windows\\DWM",
        valueName = "ColorizationColor",
    )?.let { raw ->
        parseWindowsRegistryArgbColor(raw, "ColorizationColor")?.let { return it }
    }

    // 3. Fallback to sampling the current Windows desktop wallpaper image
    queryWindowsRegistry(
        key = "HKCU\\Control Panel\\Desktop",
        valueName = "WallPaper",
    )?.let { raw ->
        parseWindowsRegistryStringValue(raw, "WallPaper")?.let { path ->
            val file = File(path)
            if (file.isFile) {
                runCatching { ImageIO.read(file) }.getOrNull()?.let { image ->
                    sampleDominantColorFromBufferedImage(image)?.let { return it }
                }
            }
        }
    }
    return null
}

private fun queryWindowsRegistry(key: String, valueName: String): String? = runCatching {
    val process = ProcessBuilder("reg", "query", key, "/v", valueName)
        .redirectErrorStream(true)
        .start()
    if (!process.waitFor(1200, TimeUnit.MILLISECONDS)) {
        process.destroyForcibly()
        return null
    }
    if (process.exitValue() != 0) return null
    process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}.getOrNull()

internal fun parseWindowsRegistryAbgrColor(rawOutput: String, valueName: String): Color? {
    val hex = extractRegistryDwordHex(rawOutput, valueName) ?: return null
    val abgr = hex.toLongOrNull(16) ?: return null
    val r = (abgr and 0xFFL).toInt()
    val g = ((abgr ushr 8) and 0xFFL).toInt()
    val b = ((abgr ushr 16) and 0xFFL).toInt()
    return Color(red = r, green = g, blue = b, alpha = 0xFF)
}

internal fun parseWindowsRegistryArgbColor(rawOutput: String, valueName: String): Color? {
    val hex = extractRegistryDwordHex(rawOutput, valueName) ?: return null
    val argb = hex.toLongOrNull(16) ?: return null
    val r = ((argb ushr 16) and 0xFFL).toInt()
    val g = ((argb ushr 8) and 0xFFL).toInt()
    val b = (argb and 0xFFL).toInt()
    return Color(red = r, green = g, blue = b, alpha = 0xFF)
}

internal fun parseWindowsRegistryStringValue(rawOutput: String, valueName: String): String? {
    val line = rawOutput.lineSequence()
        .map(String::trim)
        .firstOrNull { it.contains(valueName, ignoreCase = true) && it.contains("REG_SZ", ignoreCase = true) }
        ?: return null
    return line.substringAfter("REG_SZ", "").trim().takeIf { it.isNotBlank() }
}

private fun extractRegistryDwordHex(rawOutput: String, valueName: String): String? {
    val line = rawOutput.lineSequence()
        .map(String::trim)
        .firstOrNull { it.contains(valueName, ignoreCase = true) && it.contains("REG_DWORD", ignoreCase = true) }
        ?: return null
    val match = Regex("0x([0-9a-fA-F]+)").find(line) ?: return null
    return match.groupValues[1]
}

internal fun sampleDominantColorFromBufferedImage(image: BufferedImage): Color? {
    val w = image.width
    val h = image.height
    if (w <= 0 || h <= 0) return null
    val stepX = max(1, w / 16)
    val stepY = max(1, h / 16)
    var weightedR = 0.0
    var weightedG = 0.0
    var weightedB = 0.0
    var totalWeight = 0.0
    var fallbackR = 0.0
    var fallbackG = 0.0
    var fallbackB = 0.0
    var fallbackCount = 0

    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val argb = image.getRGB(x, y)
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 64) continue
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            fallbackR += r
            fallbackG += g
            fallbackB += b
            fallbackCount++

            val maxC = max(r, max(g, b)) / 255.0
            val minC = min(r, min(g, b)) / 255.0
            val l = (maxC + minC) * 0.5
            if (l < 0.10 || l > 0.92) continue
            val chroma = maxC - minC
            if (chroma < 0.10) continue
            val weight = chroma * (1.0 - abs(l - 0.52))
            weightedR += r * weight
            weightedG += g * weight
            weightedB += b * weight
            totalWeight += weight
        }
    }

    return if (totalWeight > 0.01) {
        Color(
            red = (weightedR / totalWeight).roundToInt().coerceIn(0, 255),
            green = (weightedG / totalWeight).roundToInt().coerceIn(0, 255),
            blue = (weightedB / totalWeight).roundToInt().coerceIn(0, 255),
            alpha = 0xFF,
        )
    } else if (fallbackCount > 0) {
        Color(
            red = (fallbackR / fallbackCount).roundToInt().coerceIn(0, 255),
            green = (fallbackG / fallbackCount).roundToInt().coerceIn(0, 255),
            blue = (fallbackB / fallbackCount).roundToInt().coerceIn(0, 255),
            alpha = 0xFF,
        )
    } else {
        null
    }
}
