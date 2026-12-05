package com.android.purebilibili.feature.home.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.pow

private val adaptiveReadabilityPixelCopyHandler by lazy(LazyThreadSafetyMode.NONE) {
    Handler(Looper.getMainLooper())
}
private val adaptiveReadabilityPixelCopyMutex = Mutex()

@Composable
actual fun rememberLiquidGlassAdaptiveReadabilityState(
    enabled: Boolean,
    samplingAllowed: Boolean,
): LiquidGlassAdaptiveReadabilityState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val activity = remember(context) { context.findLiquidGlassHostActivity() }
    val state = remember { LiquidGlassAdaptiveReadabilityState() }
    val visualActive = com.android.purebilibili.core.ui.rememberVisualWorkActive() && samplingAllowed
    LaunchedEffect(enabled, activity, lifecycle, state, visualActive) {
        if (!enabled || activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            state.reset()
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                visualActive && state.inViewport && state.sampleBounds != null
            }.collectLatest { active ->
                if (!active) return@collectLatest
                val decorView = activity.window.decorView
                val draws = Channel<Unit>(Channel.CONFLATED)
                val stopObserving = observeLiquidGlassReadabilityDraws(decorView.viewTreeObserver) {
                    draws.trySend(Unit)
                }
                draws.trySend(Unit)
                val bitmap = Bitmap.createBitmap(
                    ADAPTIVE_READABILITY_SAMPLE_WIDTH,
                    ADAPTIVE_READABILITY_SAMPLE_HEIGHT,
                    Bitmap.Config.ARGB_8888,
                )
                val pixels = IntArray(bitmap.width * bitmap.height)
                try {
                    sampleLiquidGlassReadabilityOnDraw(draws, SystemClock::uptimeMillis) {
                        val sourceBounds = state.sampleBounds?.clampedToAndroidRect(
                            width = decorView.width,
                            height = decorView.height,
                        )
                        if (sourceBounds != null) {
                            val luminance = adaptiveReadabilityPixelCopyMutex.withLock {
                                sampleWindowLuminance(activity, sourceBounds, bitmap, pixels)
                            }
                            currentCoroutineContext().ensureActive()
                            luminance?.let(state::updateLuminance)
                        }
                    }
                } finally {
                    stopObserving()
                    draws.close()
                    bitmap.recycle()
                }
            }
        }
    }
    return state
}

private suspend fun sampleWindowLuminance(
    activity: Activity,
    sourceBounds: Rect,
    bitmap: Bitmap,
    pixels: IntArray,
): Float? = withContext(NonCancellable) {
    suspendCoroutine { continuation ->
        try {
            PixelCopy.request(
                activity.window,
                sourceBounds,
                bitmap,
                { result ->
                    val luminance = if (result == PixelCopy.SUCCESS) bitmap.averageRelativeLuminance(pixels) else null
                    continuation.resume(luminance)
                },
                adaptiveReadabilityPixelCopyHandler,
            )
        } catch (_: IllegalArgumentException) {
            continuation.resume(null)
        }
    }
}

private fun Bitmap.averageRelativeLuminance(pixels: IntArray): Float {
    getPixels(pixels, 0, width, 0, 0, width, height)
    if (pixels.isEmpty()) return 0.5f
    var total = 0.0
    pixels.forEach { pixel ->
        val red = ((pixel shr 16) and 0xFF) / 255.0
        val green = ((pixel shr 8) and 0xFF) / 255.0
        val blue = (pixel and 0xFF) / 255.0
        total += 0.2126 * red.toLinearChannel() +
            0.7152 * green.toLinearChannel() +
            0.0722 * blue.toLinearChannel()
    }
    return (total / pixels.size).toFloat().coerceIn(0f, 1f)
}

private fun Double.toLinearChannel(): Double =
    if (this <= 0.04045) this / 12.92 else ((this + 0.055) / 1.055).pow(2.4)

private fun IntRect.clampedToAndroidRect(width: Int, height: Int): Rect? {
    if (width <= 0 || height <= 0) return null
    val clamped = Rect(
        left.coerceIn(0, width),
        top.coerceIn(0, height),
        right.coerceIn(0, width),
        bottom.coerceIn(0, height),
    )
    return clamped.takeIf { it.width() > 0 && it.height() > 0 }
}

private tailrec fun Context.findLiquidGlassHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLiquidGlassHostActivity()
    else -> null
}
