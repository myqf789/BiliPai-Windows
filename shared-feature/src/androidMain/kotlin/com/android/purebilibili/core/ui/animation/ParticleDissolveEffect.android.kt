package com.android.purebilibili.core.ui.animation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Window
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.animation.gl.THANOS_QUICK_TIME_SCALE
import com.android.purebilibili.core.ui.animation.gl.THANOS_TIME_SCALE
import com.android.purebilibili.core.ui.animation.gl.ThanosEffectView
import com.android.purebilibili.core.ui.animation.gl.isThanosEffectSupported
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@Composable
actual fun DissolvableVideoCard(
    isDissolving: Boolean,
    onDissolveComplete: () -> Unit,
    modifier: Modifier,
    cardId: String,
    preset: DissolveAnimationPreset,
    collapseAfterDissolve: Boolean,
    publishGlobalDissolveState: Boolean,
    keepInvisibleAfterDissolve: Boolean,
    reflowDuringFinalTail: Boolean,
    onReflowStarted: () -> Unit,
    reverseSweep: Boolean,
    originInWindow: () -> Any?,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val completionHandler = remember { Handler(Looper.getMainLooper()) }
    val contentLayer = rememberGraphicsLayer()
    var cardSize by remember(cardId) { mutableStateOf(IntSize.Zero) }
    var cardWindowBounds by remember(cardId) { mutableStateOf<RectF?>(null) }
    var hasRecordedContent by remember(cardId) { mutableStateOf(false) }
    var shouldCollapse by remember(cardId) { mutableStateOf(false) }
    var keepContentHidden by remember(cardId) { mutableStateOf(false) }
    var hasCompletedCurrentDissolve by remember(cardId) { mutableStateOf(false) }
    var effectView by remember(cardId) { mutableStateOf<ThanosEffectView?>(null) }
    val latestOnComplete by rememberUpdatedState(onDissolveComplete)
    val latestOnReflowStarted by rememberUpdatedState(onReflowStarted)
    val latestIsDissolving by rememberUpdatedState(isDissolving)
    val publishGlobalState = shouldPublishGlobalDissolveState(publishGlobalDissolveState)

    fun dispatchCompletionOnce() {
        if (!shouldDispatchDissolveCompletion(hasCompletedCurrentDissolve)) return
        hasCompletedCurrentDissolve = true
        if (publishGlobalState && DissolveAnimationManager.dissolvingCardId.value == cardId) {
            DissolveAnimationManager.stopDissolving()
        }
        latestOnComplete()
    }

    fun beginCollapse() {
        if (hasCompletedCurrentDissolve || shouldCollapse) return
        keepContentHidden = true
        shouldCollapse = true
        latestOnReflowStarted()
    }

    fun finishEffect() {
        effectView?.dispose()
        effectView = null
        if (hasCompletedCurrentDissolve || shouldCollapse) return
        if (collapseAfterDissolve) {
            beginCollapse()
        } else {
            keepContentHidden = keepInvisibleAfterDissolve
            dispatchCompletionOnce()
        }
    }

    val collapseSpec: AnimationSpec<Float> = remember(preset, reflowDuringFinalTail) {
        when (preset) {
            DissolveAnimationPreset.CLASSIC -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
            DissolveAnimationPreset.TELEGRAM_FAST,
            DissolveAnimationPreset.QUICK_PARTICLES -> if (reflowDuringFinalTail) {
                tween(240, easing = AppMotionEasing.M1Decelerate)
            } else {
                tween(135, easing = AppMotionEasing.M1Standard)
            }
        }
    }
    val heightMultiplier = animateFloatAsState(
        targetValue = if (shouldCollapse) 0f else 1f,
        animationSpec = collapseSpec,
        label = "heightCollapse",
        finishedListener = {
            if (shouldCollapse && collapseAfterDissolve) dispatchCompletionOnce()
        },
    )

    LaunchedEffect(isDissolving, cardId) {
        if (!isDissolving) {
            effectView?.dispose()
            effectView = null
            shouldCollapse = false
            keepContentHidden = false
            return@LaunchedEffect
        }
        hasCompletedCurrentDissolve = false
        val window = findWindow(context)
        if (window == null || !isThanosEffectSupported(context)) {
            finishEffect()
            return@LaunchedEffect
        }
        val ready = withTimeoutOrNull(500L) {
            snapshotFlow { hasRecordedContent && cardWindowBounds != null }
                .first { it }
        }
        if (ready != true) {
            finishEffect()
            return@LaunchedEffect
        }
        val bitmap: Bitmap? = try {
            withTimeoutOrNull(500L) {
                contentLayer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: RuntimeException) {
            android.util.Log.w("ThanosEffect", "Cannot capture video card", error)
            null
        }
        val bounds = cardWindowBounds
        if (bitmap == null || bounds == null) {
            bitmap?.recycle()
            finishEffect()
            return@LaunchedEffect
        }
        val resolvedOrigin = when (val origin = originInWindow()) {
            is PointF -> origin
            is Offset -> PointF(origin.x, origin.y)
            else -> null
        }
        effectView = ThanosEffectView.attach(
            window = window,
            bitmap = bitmap,
            windowBounds = bounds,
            onFirstFrame = {
                keepContentHidden = true
                if (publishGlobalState && cardId.isNotEmpty()) {
                    DissolveAnimationManager.startDissolving(cardId)
                }
            },
            onComplete = { finishEffect() },
            onFinalTail = {
                if (reflowDuringFinalTail && collapseAfterDissolve) beginCollapse()
            },
            sweepReversed = reverseSweep,
            originInWindow = resolvedOrigin,
            timeScale = if (preset == DissolveAnimationPreset.QUICK_PARTICLES) {
                THANOS_QUICK_TIME_SCALE
            } else {
                THANOS_TIME_SCALE
            },
        )
        if (effectView == null) {
            if (!bitmap.isRecycled) bitmap.recycle()
            finishEffect()
            return@LaunchedEffect
        }
        delay(5000L)
        if (!hasCompletedCurrentDissolve && !shouldCollapse) finishEffect()
    }

    DisposableEffect(cardId) {
        onDispose {
            effectView?.dispose()
            effectView = null
            if (latestIsDissolving) {
                completionHandler.post { dispatchCompletionOnce() }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { if (!shouldCollapse) cardSize = it }
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                cardWindowBounds = RectF(
                    position.x, position.y,
                    position.x + coordinates.size.width,
                    position.y + coordinates.size.height,
                )
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val height = if (shouldCollapse) {
                    (cardSize.height * heightMultiplier.value).roundToInt().coerceAtLeast(0)
                } else {
                    placeable.height
                }
                layout(placeable.width, height) { placeable.placeRelative(0, 0) }
            },
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { alpha = if (keepContentHidden) 0f else 1f }
                .drawWithContent {
                    contentLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(contentLayer)
                    if (!hasRecordedContent && shouldCreateDissolveBitmap(size.width.toInt(), size.height.toInt())) {
                        hasRecordedContent = true
                    }
                },
        ) { content() }
    }
}

private fun findWindow(context: Context): Window? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx.window
        ctx = ctx.baseContext
    }
    return null
}
