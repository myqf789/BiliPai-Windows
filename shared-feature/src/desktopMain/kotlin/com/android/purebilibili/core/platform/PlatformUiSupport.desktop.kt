package com.android.purebilibili.core.platform

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

actual fun platformSdkInt(): Int = 33

actual fun platformSupportsGraphicsBlurEffect(): Boolean = true

actual fun platformSupportsOffscreenBackdropCapture(): Boolean = false

actual fun platformDynamicDarkColorScheme(context: PlatformContext): ColorScheme? = null

actual fun platformDynamicLightColorScheme(context: PlatformContext): ColorScheme? = null

actual fun platformPathInterpolatorEasing(
    c1x: Float,
    c1y: Float,
    c2x: Float,
    c2y: Float,
): Easing = CubicBezierEasing(c1x, c1y, c2x, c2y)

actual fun platformFastOutExtraSlowInEasing(): Easing =
    CubicBezierEasing(0.05f, 0.0f, 0.133333f, 1.0f)

@Composable
actual fun rememberDeviceDisplayCornerRadiusPx(): Float = 0f

@Composable
actual fun rememberAppPlatformOverscrollFactory(): androidx.compose.foundation.OverscrollFactory? =
    androidx.compose.foundation.LocalOverscrollFactory.current

actual fun Modifier.platformBlurEffect(radiusPx: Float): Modifier =
    if (radiusPx > 0.01f) {
        this.graphicsLayer {
            renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
        }
    } else {
        this
    }

@Composable
actual fun rememberPlatformWindowToken(): Any? = Unit

@Composable
actual fun PlatformPredictiveBackProgressHandler(
    enabled: Boolean,
    onBack: suspend (progressFlow: Flow<Float>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = state,
        isBackEnabled = enabled,
        onBackCompleted = {
            scope.launch { onBack(emptyFlow()) }
        },
    )
}

actual fun isPlatformDebugLoggable(tag: String): Boolean = false
