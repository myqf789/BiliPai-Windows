package com.android.purebilibili.core.plugin.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalUiSkinState = compositionLocalOf { UiSkinState() }

fun parseUiSkinColor(value: String?, fallback: Color): Color {
    val normalized = value?.trim()?.takeIf { it.isNotBlank() } ?: return fallback
    val hex = normalized.removePrefix("#")
    val argb = when (hex.length) {
        6 -> hex.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> hex.toLongOrNull(16)
        else -> null
    } ?: return fallback
    return Color(argb.toInt())
}

fun UiSkinState.assetPath(
    surface: UiSkinSurface,
    selector: (UiSkinAssets) -> String?
): String? {
    val skin = activeSkin?.takeIf { enabled && surface in it.manifest.surfaces } ?: return null
    return skin.assetFilePath(selector(skin.manifest.assets))
}

@Composable
expect fun UiSkinAnimatedAsset(
    path: String,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    iterations: Int = Int.MAX_VALUE,
    contentDescription: String? = null,
)
