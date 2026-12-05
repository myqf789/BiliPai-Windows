package com.android.purebilibili.core.ui.animation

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlinx.coroutines.delay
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
    var cardSize by remember(cardId) { mutableStateOf(IntSize.Zero) }
    var shouldCollapse by remember(cardId) { mutableStateOf(false) }
    var keepContentHidden by remember(cardId) { mutableStateOf(false) }
    var hasCompletedCurrentDissolve by remember(cardId) { mutableStateOf(false) }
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

    val fadeAlpha = animateFloatAsState(
        targetValue = if (isDissolving || keepContentHidden) 0f else 1f,
        animationSpec = tween(durationMillis = 160, easing = AppMotionEasing.M1Standard),
        label = "desktopDissolveAlpha",
    )
    val collapseSpec: AnimationSpec<Float> = remember(preset, reflowDuringFinalTail) {
        when (preset) {
            DissolveAnimationPreset.CLASSIC -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
            DissolveAnimationPreset.TELEGRAM_FAST,
            DissolveAnimationPreset.QUICK_PARTICLES -> tween(
                durationMillis = if (reflowDuringFinalTail) 220 else 135,
                easing = AppMotionEasing.M1Standard,
            )
        }
    }
    val heightMultiplier = animateFloatAsState(
        targetValue = if (shouldCollapse) 0f else 1f,
        animationSpec = collapseSpec,
        label = "desktopDissolveHeight",
        finishedListener = {
            if (shouldCollapse && collapseAfterDissolve) dispatchCompletionOnce()
        },
    )

    LaunchedEffect(isDissolving, cardId) {
        if (!isDissolving) {
            shouldCollapse = false
            keepContentHidden = false
            return@LaunchedEffect
        }
        hasCompletedCurrentDissolve = false
        if (publishGlobalState && cardId.isNotEmpty()) {
            DissolveAnimationManager.startDissolving(cardId)
        }
        delay(160L)
        keepContentHidden = true
        if (collapseAfterDissolve) {
            shouldCollapse = true
            latestOnReflowStarted()
        } else {
            keepContentHidden = keepInvisibleAfterDissolve
            dispatchCompletionOnce()
        }
    }

    DisposableEffect(cardId) {
        onDispose {
            if (latestIsDissolving) dispatchCompletionOnce()
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { if (!shouldCollapse) cardSize = it }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val height = if (shouldCollapse) {
                    (cardSize.height * heightMultiplier.value).roundToInt().coerceAtLeast(0)
                } else {
                    placeable.height
                }
                layout(placeable.width, height) { placeable.placeRelative(0, 0) }
            }
            .graphicsLayer { alpha = fadeAlpha.value },
    ) {
        content()
    }
}
