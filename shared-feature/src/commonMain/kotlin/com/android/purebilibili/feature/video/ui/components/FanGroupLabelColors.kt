package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.calculateContrastRatio

fun resolveFanGroupLabelTextColor(
    fanColorHex: String?,
    backgroundColor: Color,
    fallbackColor: Color,
    minimumContrast: Float = 4.5f
): Color {
    val candidate = parseFanGroupHexColorOrNull(fanColorHex) ?: return fallbackColor
    return if (calculateContrastRatio(candidate, backgroundColor) >= minimumContrast) {
        candidate
    } else {
        fallbackColor
    }
}

private fun parseFanGroupHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val text = hex.trim().removePrefix("#")
    val argb = when (text.length) {
        6 -> "FF$text"
        8 -> text
        else -> return null
    }
    return runCatching { Color(argb.toLong(16).toInt()) }.getOrNull()
}
