package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo

@Composable
actual fun Modifier.foldablePaneFallbackFrostedEffect(
    adaptiveInfo: AppWindowAdaptiveInfo,
    intensity: FoldableUnfoldFrostIntensity,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    enabled: Boolean,
): Modifier = this

@Composable
actual fun rememberDetectedFoldableFormFactor(
    adaptiveInfo: AppWindowAdaptiveInfo,
): FoldableFormFactor = FoldableFormFactor.UNKNOWN

@Composable
actual fun rememberFoldableUnfoldEffectSupported(
    adaptiveInfo: AppWindowAdaptiveInfo,
): Boolean = false

/**
 * 桌面端折叠预览等效降级：无 AGSL 铰链硬件时，用 Skiko BlurEffect 与折痕半透磨砂光影实时响应预览角度与形态。
 */
@Composable
actual fun Modifier.foldableUnfoldPreviewEffect(
    hingeAngleProvider: () -> Float,
    intensity: FoldableUnfoldFrostIntensity,
    foldMode: FoldableUnfoldFoldMode,
    isDarkTheme: Boolean,
    liquidGlassEnabled: Boolean,
    formFactor: FoldableFormFactor,
): Modifier {
    val densityScale = LocalDensity.current.density
    val latestAngleProvider = rememberUpdatedState(hingeAngleProvider)
    val latestIntensity = rememberUpdatedState(intensity)
    val latestFoldMode = rememberUpdatedState(foldMode)
    val latestDark = rememberUpdatedState(isDarkTheme)
    val latestLiquidGlass = rememberUpdatedState(liquidGlassEnabled)
    val latestFormFactor = rememberUpdatedState(formFactor)

    return this
        .graphicsLayer {
            val preview = resolveFoldableUnfoldPreviewState(
                hingeAngleDegrees = latestAngleProvider.value(),
                intensity = latestIntensity.value,
                foldMode = latestFoldMode.value,
                formFactor = latestFormFactor.value,
            )
            if (preview.tiltDegrees < FOLDABLE_UNFOLD_TILT_EPSILON || size.width <= 1f || size.height <= 1f) {
                renderEffect = null
                clip = false
                return@graphicsLayer
            }
            val profile = resolveFoldableUnfoldShaderProfile(latestIntensity.value)
            val tiltFraction = (preview.tiltDegrees / profile.maxInnerTiltDegrees.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val blurRadiusPx = profile.maxBlurRadiusDp * densityScale * 0.42f * tiltFraction
            if (blurRadiusPx > 0.5f) {
                renderEffect = BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
                clip = true
            } else {
                renderEffect = null
                clip = false
            }
        }
        .drawWithContent {
            drawContent()
            val preview = resolveFoldableUnfoldPreviewState(
                hingeAngleDegrees = latestAngleProvider.value(),
                intensity = latestIntensity.value,
                foldMode = latestFoldMode.value,
                formFactor = latestFormFactor.value,
            )
            if (preview.tiltDegrees < FOLDABLE_UNFOLD_TILT_EPSILON || size.width <= 1f || size.height <= 1f) {
                return@drawWithContent
            }
            val profile = resolveFoldableUnfoldShaderProfile(latestIntensity.value)
            val tiltFraction = (preview.tiltDegrees / profile.maxInnerTiltDegrees.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val dark = latestDark.value
            val veilTint = if (dark) Color(0xFF0E1118) else Color.White
            val veilAlpha = ((1f - profile.minLightKeep) * 0.45f * tiltFraction).coerceIn(0f, 0.35f)
            val firstHalfAlpha = if (preview.paneSide <= 0f) veilAlpha else 0f
            val secondHalfAlpha = if (preview.paneSide >= 0f) veilAlpha else 0f
            val glassBoost = if (latestLiquidGlass.value) 1.35f else 1f
            val sheenAlpha = (profile.creaseHighlightStrength * glassBoost * tiltFraction).coerceIn(0f, 0.42f)
            val creaseColor = (if (dark) Color(0xFFD8E4FF) else Color.White).copy(alpha = sheenAlpha)
            val colorStops = arrayOf(
                0.0f to veilTint.copy(alpha = firstHalfAlpha),
                0.46f to veilTint.copy(alpha = firstHalfAlpha * 0.25f),
                0.50f to creaseColor,
                0.54f to veilTint.copy(alpha = secondHalfAlpha * 0.25f),
                1.0f to veilTint.copy(alpha = secondHalfAlpha),
            )
            val brush = if (preview.isFlip) {
                Brush.verticalGradient(colorStops = colorStops, startY = 0f, endY = size.height)
            } else {
                Brush.horizontalGradient(colorStops = colorStops, startX = 0f, endX = size.width)
            }
            drawRect(brush = brush)
        }
}
