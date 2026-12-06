package com.android.purebilibili.core.platform

import android.graphics.Path
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.RoundedCorner
import android.view.animation.PathInterpolator
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val AndroidFastOutExtraSlowInInterpolator by lazy {
    PathInterpolator(
        Path().apply {
            moveTo(0f, 0f)
            cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
            cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
        }
    )
}

actual fun platformSdkInt(): Int = Build.VERSION.SDK_INT

actual fun platformSupportsGraphicsBlurEffect(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual fun platformSupportsOffscreenBackdropCapture(): Boolean = true

actual fun platformDynamicDarkColorScheme(context: PlatformContext): ColorScheme? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context) else null

actual fun platformDynamicLightColorScheme(context: PlatformContext): ColorScheme? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicLightColorScheme(context) else null

actual fun platformPathInterpolatorEasing(
    c1x: Float,
    c1y: Float,
    c2x: Float,
    c2y: Float,
): Easing {
    val path = Path().apply {
        moveTo(0f, 0f)
        cubicTo(c1x, c1y, c2x, c2y, 1f, 1f)
    }
    val interpolator = PathInterpolator(path)
    return Easing { x -> interpolator.getInterpolation(x) }
}

actual fun platformFastOutExtraSlowInEasing(): Easing = Easing { fraction ->
    AndroidFastOutExtraSlowInInterpolator.getInterpolation(fraction)
}

@Composable
actual fun rememberAppPlatformOverscrollFactory(): androidx.compose.foundation.OverscrollFactory? =
    androidx.compose.foundation.rememberPlatformOverscrollFactory()

@Composable
actual fun rememberDeviceDisplayCornerRadiusPx(): Float {
    val view = LocalView.current
    return remember(view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@remember 0f
        val insets = view.rootWindowInsets ?: return@remember 0f
        listOf(
            RoundedCorner.POSITION_TOP_LEFT,
            RoundedCorner.POSITION_TOP_RIGHT,
            RoundedCorner.POSITION_BOTTOM_LEFT,
            RoundedCorner.POSITION_BOTTOM_RIGHT,
        ).maxOfOrNull { position -> insets.getRoundedCorner(position)?.radius ?: 0 }?.toFloat() ?: 0f
    }
}

actual fun Modifier.platformBlurEffect(radiusPx: Float): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusPx > 0.01f) {
        this.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else {
        this
    }

@Composable
actual fun rememberPlatformWindowToken(): Any? = LocalView.current

@Composable
actual fun PlatformPredictiveBackProgressHandler(
    enabled: Boolean,
    onBack: suspend (progressFlow: Flow<Float>) -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { backEvents ->
        onBack(backEvents.map { it.progress })
    }
}

actual fun isPlatformDebugLoggable(tag: String): Boolean =
    android.util.Log.isLoggable(tag, android.util.Log.DEBUG)
