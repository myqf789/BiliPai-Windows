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

data class UiSkinExtendedSurfaceInfo(
    val skinId: String,
    val displayName: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val coverImagePath: String? = null,
    val commentCardBgPath: String? = null,
    val fanCardImagePath: String? = null,
)

fun UiSkinState.resolveExtendedSurfaceInfo(fallbackAccent: Color): UiSkinExtendedSurfaceInfo? {
    val skin = activeSkin?.takeIf { enabled } ?: return null
    val colors = skin.manifest.colors
    val primary = listOf(
        colors.topAtmosphereTint,
        colors.bottomBarSelectedTint,
        colors.bottomBarTrimTint,
        colors.liquidGlassSurfaceTint,
    ).firstNotNullOfOrNull { raw ->
        parseUiSkinColor(raw, Color.Unspecified).takeUnless { it == Color.Unspecified }
    } ?: fallbackAccent
    val secondary = listOf(
        colors.bottomBarTrimTint,
        colors.sideBackgroundTint,
        colors.searchCapsuleTint,
    ).firstNotNullOfOrNull { raw ->
        parseUiSkinColor(raw, Color.Unspecified).takeUnless { it == Color.Unspecified }
    } ?: primary
    return UiSkinExtendedSurfaceInfo(
        skinId = skin.skinId,
        displayName = skin.displayName,
        accentColor = primary,
        secondaryColor = secondary,
        coverImagePath = skin.assetFilePath(skin.manifest.assets.coverImage),
        commentCardBgPath = assetPath(UiSkinSurface.COMMENT_CARD) { it.commentCardBgImage },
        fanCardImagePath = assetPath(UiSkinSurface.COMMENT_CARD) { it.fanCardImage },
    )
}

@Composable
expect fun UiSkinAnimatedAsset(
    path: String,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    iterations: Int = Int.MAX_VALUE,
    contentDescription: String? = null,
)
