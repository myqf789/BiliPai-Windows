package com.android.purebilibili.feature.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt

internal const val ADAPTIVE_READABILITY_SAMPLE_WIDTH = 24
internal const val ADAPTIVE_READABILITY_SAMPLE_HEIGHT = 8
private const val ADAPTIVE_READABILITY_LIGHT_TO_DARK_THRESHOLD = 0.58f
private const val ADAPTIVE_READABILITY_DARK_TO_LIGHT_THRESHOLD = 0.42f

enum class LiquidGlassAdaptiveForegroundTone {
    DARK,
    LIGHT,
}

fun resolveLiquidGlassAdaptiveForegroundTone(
    previous: LiquidGlassAdaptiveForegroundTone?,
    backgroundLuminance: Float,
): LiquidGlassAdaptiveForegroundTone {
    val luminance = backgroundLuminance.coerceIn(0f, 1f)
    return when (previous) {
        null -> if (luminance >= 0.5f) {
            LiquidGlassAdaptiveForegroundTone.DARK
        } else {
            LiquidGlassAdaptiveForegroundTone.LIGHT
        }
        LiquidGlassAdaptiveForegroundTone.DARK ->
            if (luminance < ADAPTIVE_READABILITY_DARK_TO_LIGHT_THRESHOLD) {
                LiquidGlassAdaptiveForegroundTone.LIGHT
            } else {
                previous
            }
        LiquidGlassAdaptiveForegroundTone.LIGHT ->
            if (luminance > ADAPTIVE_READABILITY_LIGHT_TO_DARK_THRESHOLD) {
                LiquidGlassAdaptiveForegroundTone.DARK
            } else {
                previous
            }
    }
}

@Stable
class LiquidGlassAdaptiveReadabilityState {
    internal var sampleBounds: IntRect? by mutableStateOf(null)
        private set

    internal var inViewport by mutableStateOf(false)

    var foregroundTone: LiquidGlassAdaptiveForegroundTone? by mutableStateOf(null)
        private set

    internal fun updateBounds(bounds: ComposeRect) {
        val left = bounds.left.roundToInt()
        val top = bounds.top.roundToInt()
        val right = bounds.right.roundToInt()
        val bottom = bounds.bottom.roundToInt()
        sampleBounds = if (right > left && bottom > top) {
            IntRect(left, top, right, bottom)
        } else {
            null
        }
    }

    internal fun updateLuminance(luminance: Float) {
        foregroundTone = resolveLiquidGlassAdaptiveForegroundTone(
            previous = foregroundTone,
            backgroundLuminance = luminance,
        )
    }

    internal fun reset() {
        sampleBounds = null
        foregroundTone = null
    }
}

@Composable
expect fun rememberLiquidGlassAdaptiveReadabilityState(
    enabled: Boolean,
    samplingAllowed: Boolean = true,
): LiquidGlassAdaptiveReadabilityState

fun Modifier.trackLiquidGlassAdaptiveReadability(
    state: LiquidGlassAdaptiveReadabilityState,
    enabled: Boolean,
): Modifier = if (enabled) {
    onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        val viewport = coordinates.findRootCoordinates().boundsInWindow()
        state.inViewport = coordinates.isAttached && bounds.width > 0f && bounds.height > 0f && bounds.overlaps(viewport)
        state.updateBounds(bounds)
    }
} else {
    this
}

@Composable
fun rememberLiquidGlassAdaptiveContentColor(
    stableColor: Color,
    state: LiquidGlassAdaptiveReadabilityState,
    enabled: Boolean,
    contrastBackgroundColor: Color? = null,
): Color {
    val sampledColor = if (enabled) {
        when (state.foregroundTone) {
            LiquidGlassAdaptiveForegroundTone.DARK -> Color.Black.copy(alpha = 0.90f)
            LiquidGlassAdaptiveForegroundTone.LIGHT -> Color.White.copy(alpha = 0.96f)
            null -> stableColor
        }
    } else {
        stableColor
    }
    val targetColor = resolveLiquidGlassContrastGuardedForeground(
        sampledColor = sampledColor,
        stableColor = stableColor,
        backgroundColor = contrastBackgroundColor,
    )
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 240),
        label = "liquidGlassAdaptiveContentColor",
    )
    return animatedColor
}

fun resolveLiquidGlassContrastGuardedForeground(
    sampledColor: Color,
    stableColor: Color,
    backgroundColor: Color?,
    minimumContrastRatio: Float = 3f,
): Color {
    val background = backgroundColor ?: return sampledColor
    if (liquidGlassContrastRatio(sampledColor, background) >= minimumContrastRatio) {
        return sampledColor
    }
    if (liquidGlassContrastRatio(stableColor, background) >= minimumContrastRatio) {
        return stableColor
    }
    return listOf(Color.Black, Color.White)
        .maxBy { candidate -> liquidGlassContrastRatio(candidate, background) }
}

private fun liquidGlassContrastRatio(foreground: Color, background: Color): Float {
    val lighter = maxOf(foreground.luminance(), background.luminance())
    val darker = minOf(foreground.luminance(), background.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}
