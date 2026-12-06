package com.android.purebilibili.core.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.assetPath
import com.android.purebilibili.core.plugin.skin.parseUiSkinColor
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.feature.home.localFileImageModel
import kotlin.math.max
import kotlin.math.min

@Immutable
data class ThemeAtmosphereSpec(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val headerWash: Color,
    val primaryAlpha: Float,
    val secondaryAlpha: Float,
    val headerWashAlpha: Float,
    val topAtmosphereImagePath: String? = null,
    val topAtmosphereAlpha: Float = 0f,
    val hasActiveSkin: Boolean = false,
    val activeSkinId: String? = null,
    val activeSkinName: String? = null,
)

private val AtmosphereBannerFeatherBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.40f to Color.Black.copy(alpha = 0.72f),
    0.78f to Color.Black.copy(alpha = 0.22f),
    1.00f to Color.Transparent,
)

private fun Color.chromaSpread(): Float {
    val maxC = max(red, max(green, blue))
    val minC = min(red, min(green, blue))
    return maxC - minC
}

private fun harmonizeSkinGlowColor(
    candidate: Color,
    fallbackAccent: Color,
): Color {
    if (candidate == Color.Unspecified) return fallbackAccent
    return if (candidate.chromaSpread() < 0.08f) {
        lerp(candidate, fallbackAccent, 0.58f)
    } else {
        candidate
    }
}

fun resolveThemeAtmosphereSpec(
    uiSkinState: UiSkinState,
    primaryColor: Color,
    tertiaryColor: Color,
    surfaceColor: Color,
    backgroundColor: Color,
    isDark: Boolean = backgroundColor.luminance() < 0.5f,
    isAmoled: Boolean = isDark && backgroundColor.luminance() < 0.015f && surfaceColor.luminance() < 0.015f,
    hasGlobalWallpaper: Boolean = false,
): ThemeAtmosphereSpec {
    val activeSkin = uiSkinState.activeSkin?.takeIf { uiSkinState.enabled }
    val colors = activeSkin?.manifest?.colors
    val skinTopTint = parseUiSkinColor(colors?.topAtmosphereTint, Color.Unspecified)
    val skinBottomTint = parseUiSkinColor(colors?.bottomBarTrimTint, Color.Unspecified)
    val skinGlassTint = parseUiSkinColor(colors?.liquidGlassSurfaceTint, Color.Unspecified)
    val skinSideTint = parseUiSkinColor(colors?.sideBackgroundTint, Color.Unspecified)
    val skinSearchTint = parseUiSkinColor(colors?.searchCapsuleTint, Color.Unspecified)

    val rawPrimary = listOf(skinTopTint, skinGlassTint, skinBottomTint, skinSideTint)
        .firstOrNull { it != Color.Unspecified } ?: Color.Unspecified
    val rawSecondary = listOf(skinBottomTint, skinSideTint, skinSearchTint, skinGlassTint)
        .firstOrNull { it != Color.Unspecified } ?: Color.Unspecified

    val hasActiveSkin = activeSkin != null
    val primaryGlow = if (hasActiveSkin) {
        harmonizeSkinGlowColor(rawPrimary, primaryColor)
    } else {
        primaryColor
    }
    val secondaryGlow = if (hasActiveSkin) {
        harmonizeSkinGlowColor(rawSecondary, tertiaryColor)
    } else {
        tertiaryColor
    }
    val headerWash = if (hasActiveSkin && skinTopTint != Color.Unspecified) {
        harmonizeSkinGlowColor(skinTopTint, primaryGlow)
    } else {
        primaryGlow
    }

    val topAtmosphereImagePath = uiSkinState.assetPath(UiSkinSurface.HOME_TOP_CHROME) {
        it.topAtmosphere ?: it.homeTopTabBackground
    } ?: uiSkinState.assetPath(UiSkinSurface.PROFILE) {
        it.homeProfileBackground ?: it.homeProfileSquaredBackground
    }

    val (primaryAlpha, secondaryAlpha, headerWashAlpha, topArtworkAlpha) = when {
        isAmoled && isDark -> QuadAlpha(
            primary = if (hasActiveSkin) 0.11f else 0.07f,
            secondary = if (hasActiveSkin) 0.08f else 0.05f,
            header = if (hasActiveSkin) 0.12f else 0.06f,
            artwork = if (hasActiveSkin) 0.12f else 0f,
        )
        hasGlobalWallpaper -> QuadAlpha(
            primary = if (hasActiveSkin) 0.10f else 0.06f,
            secondary = if (hasActiveSkin) 0.07f else 0.04f,
            header = if (hasActiveSkin) 0.09f else 0.05f,
            artwork = if (hasActiveSkin) 0.10f else 0f,
        )
        hasActiveSkin -> QuadAlpha(
            primary = if (isDark) 0.22f else 0.18f,
            secondary = if (isDark) 0.16f else 0.13f,
            header = if (isDark) 0.20f else 0.16f,
            artwork = if (isDark) 0.16f else 0.19f,
        )
        else -> QuadAlpha(
            primary = if (isDark) 0.16f else 0.11f,
            secondary = if (isDark) 0.11f else 0.08f,
            header = if (isDark) 0.14f else 0.09f,
            artwork = 0f,
        )
    }

    return ThemeAtmosphereSpec(
        primaryGlow = primaryGlow,
        secondaryGlow = secondaryGlow,
        headerWash = headerWash,
        primaryAlpha = primaryAlpha,
        secondaryAlpha = secondaryAlpha,
        headerWashAlpha = headerWashAlpha,
        topAtmosphereImagePath = topAtmosphereImagePath,
        topAtmosphereAlpha = if (topAtmosphereImagePath != null) topArtworkAlpha else 0f,
        hasActiveSkin = hasActiveSkin,
        activeSkinId = activeSkin?.skinId,
        activeSkinName = activeSkin?.displayName,
    )
}

private data class QuadAlpha(
    val primary: Float,
    val secondary: Float,
    val header: Float,
    val artwork: Float,
)

@Composable
fun rememberThemeAtmosphereSpec(
    hasGlobalWallpaper: Boolean = LocalGlobalWallpaperBackdropVisible.current,
): ThemeAtmosphereSpec {
    val uiSkinState = LocalUiSkinState.current
    val colorScheme = MaterialTheme.colorScheme
    val backgroundColor = AppSurfaceTokens.chromeBackground()
    val surfaceColor = AppSurfaceTokens.surface()
    val primaryColor = colorScheme.primary
    val tertiaryColor = colorScheme.tertiary
    val isDark = backgroundColor.luminance() < 0.5f
    val isAmoled = isDark && backgroundColor.luminance() < 0.015f && surfaceColor.luminance() < 0.015f
    return remember(
        uiSkinState,
        primaryColor,
        tertiaryColor,
        surfaceColor,
        backgroundColor,
        isDark,
        isAmoled,
        hasGlobalWallpaper,
    ) {
        resolveThemeAtmosphereSpec(
            uiSkinState = uiSkinState,
            primaryColor = primaryColor,
            tertiaryColor = tertiaryColor,
            surfaceColor = surfaceColor,
            backgroundColor = backgroundColor,
            isDark = isDark,
            isAmoled = isAmoled,
            hasGlobalWallpaper = hasGlobalWallpaper,
        )
    }
}

/**
 * Zero-FPS idle ambient radial/gradient wash driven by the active theme and UI skin.
 * Uses [drawWithCache] so static screens never allocate or re-render while idle.
 */
fun Modifier.themeAtmosphereBackground(
    spec: ThemeAtmosphereSpec,
    baseColor: Color = Color.Unspecified,
): Modifier = this.drawWithCache {
    val width = size.width.coerceAtLeast(1f)
    val height = size.height.coerceAtLeast(1f)
    val primaryRadius = (max(width, height) * 0.72f).coerceAtLeast(1f)
    val secondaryRadius = (max(width, height) * 0.65f).coerceAtLeast(1f)
    val topOrb = Brush.radialGradient(
        colors = listOf(
            spec.primaryGlow.copy(alpha = spec.primaryAlpha),
            spec.primaryGlow.copy(alpha = spec.primaryAlpha * 0.35f),
            Color.Transparent,
        ),
        center = Offset(width * 0.14f, height * 0.06f),
        radius = primaryRadius,
    )
    val bottomOrb = Brush.radialGradient(
        colors = listOf(
            spec.secondaryGlow.copy(alpha = spec.secondaryAlpha),
            spec.secondaryGlow.copy(alpha = spec.secondaryAlpha * 0.30f),
            Color.Transparent,
        ),
        center = Offset(width * 0.88f, height * 0.90f),
        radius = secondaryRadius,
    )
    val topWash = Brush.verticalGradient(
        colors = listOf(
            spec.headerWash.copy(alpha = spec.headerWashAlpha),
            spec.headerWash.copy(alpha = spec.headerWashAlpha * 0.32f),
            Color.Transparent,
        ),
        startY = 0f,
        endY = height * 0.38f,
    )
    onDrawBehind {
        if (baseColor != Color.Unspecified && baseColor.alpha > 0f) {
            drawRect(baseColor)
        }
        drawRect(topWash)
        drawRect(topOrb)
        drawRect(bottomOrb)
    }
}

@Composable
fun ThemeAtmosphereBackdrop(
    modifier: Modifier = Modifier,
    baseColor: Color = Color.Unspecified,
    showSkinTopArtwork: Boolean = true,
    spec: ThemeAtmosphereSpec = rememberThemeAtmosphereSpec(),
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .themeAtmosphereBackground(spec = spec, baseColor = baseColor)
            .clearAndSetSemantics {},
    ) {
        val artworkPath = spec.topAtmosphereImagePath
        if (showSkinTopArtwork && !artworkPath.isNullOrBlank() && spec.topAtmosphereAlpha > 0.01f) {
            AsyncImage(
                model = localFileImageModel(artworkPath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                alpha = spec.topAtmosphereAlpha,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = AtmosphereBannerFeatherBrush,
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    .clearAndSetSemantics {},
            )
        }
    }
}
