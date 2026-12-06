package com.android.purebilibili.core.platform

import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow

val LocalPlatformContext = compositionLocalOf { AppRuntimeContext.require() }

/**
 * Low-level UI & graphics multiplatform primitives for `:shared-feature`
 * (API level checks, RenderEffect blur, PathInterpolator easing, dynamic Material colors, predictive back).
 */
expect fun platformSdkInt(): Int

expect fun platformSupportsGraphicsBlurEffect(): Boolean

expect fun platformSupportsOffscreenBackdropCapture(): Boolean

expect fun platformDynamicDarkColorScheme(context: PlatformContext): ColorScheme?

expect fun platformDynamicLightColorScheme(context: PlatformContext): ColorScheme?

expect fun platformPathInterpolatorEasing(
    c1x: Float,
    c1y: Float,
    c2x: Float,
    c2y: Float,
): Easing

expect fun platformFastOutExtraSlowInEasing(): Easing

@Composable
expect fun rememberDeviceDisplayCornerRadiusPx(): Float

@Composable
expect fun rememberAppPlatformOverscrollFactory(): androidx.compose.foundation.OverscrollFactory?

expect fun Modifier.platformBlurEffect(radiusPx: Float): Modifier

@Composable
expect fun rememberPlatformWindowToken(): Any?

@Composable
expect fun PlatformPredictiveBackProgressHandler(
    enabled: Boolean = true,
    onBack: suspend (progressFlow: Flow<Float>) -> Unit,
)
