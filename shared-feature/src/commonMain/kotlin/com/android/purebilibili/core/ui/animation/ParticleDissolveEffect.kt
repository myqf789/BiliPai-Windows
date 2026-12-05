package com.android.purebilibili.core.ui.animation

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.store.CardRemovalDissolveMode

object DissolveAnimationManager {
    private val _isAnyCardDissolving = mutableStateOf(false)
    val isAnyCardDissolving: State<Boolean> = _isAnyCardDissolving

    private val _dissolvingCardId = mutableStateOf<String?>(null)
    val dissolvingCardId: State<String?> = _dissolvingCardId

    fun startDissolving(cardId: String) {
        _dissolvingCardId.value = cardId
        _isAnyCardDissolving.value = true
    }

    fun stopDissolving() {
        _dissolvingCardId.value = null
        _isAnyCardDissolving.value = false
    }
}

enum class DissolveAnimationPreset {
    CLASSIC,
    TELEGRAM_FAST,
    QUICK_PARTICLES,
}

val CardRemovalDissolveMode.animationPreset: DissolveAnimationPreset
    get() = if (this == CardRemovalDissolveMode.QUICK) {
        DissolveAnimationPreset.QUICK_PARTICLES
    } else {
        DissolveAnimationPreset.TELEGRAM_FAST
    }

fun shouldWrapWithDissolveAnimation(isDissolving: Boolean): Boolean = isDissolving

fun shouldJiggleOnDissolve(
    enabled: Boolean,
    isAnyCardDissolving: Boolean,
    dissolvingCardId: String?,
    cardId: String,
    isCurrentCardDissolving: Boolean,
): Boolean {
    if (!enabled || isCurrentCardDissolving) return false
    return isAnyCardDissolving && dissolvingCardId != cardId
}

fun shouldPublishGlobalDissolveState(publishGlobalState: Boolean): Boolean = publishGlobalState

fun shouldCreateDissolveBitmap(width: Int, height: Int): Boolean = width > 0 && height > 0

fun shouldDispatchDissolveCompletion(hasCompletedCurrentDissolve: Boolean): Boolean = !hasCompletedCurrentDissolve

@Composable
fun Modifier.jiggleOnDissolve(
    cardId: String,
    enabled: Boolean = true,
    isCurrentCardDissolving: Boolean = false,
): Modifier {
    if (!enabled) return this
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val observedModifier = this.then(animationGate.modifier)

    val isDissolving by DissolveAnimationManager.isAnyCardDissolving
    val dissolvingId by DissolveAnimationManager.dissolvingCardId
    val shouldJiggle = shouldJiggleOnDissolve(
        enabled = enabled,
        isAnyCardDissolving = isDissolving,
        dissolvingCardId = dissolvingId,
        cardId = cardId,
        isCurrentCardDissolving = isCurrentCardDissolving,
    )

    if (!shouldJiggle || !animationGate.active) return observedModifier

    val infiniteTransition = rememberInfiniteTransition(label = "jiggle")

    val rotation = infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(80, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "jiggleRotation",
    )

    val offsetX = infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(60, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "jiggleOffset",
    )

    return observedModifier.graphicsLayer {
        rotationZ = rotation.value
        translationX = offsetX.value
    }
}

@Composable
expect fun DissolvableVideoCard(
    isDissolving: Boolean,
    onDissolveComplete: () -> Unit,
    modifier: Modifier = Modifier,
    cardId: String = "",
    preset: DissolveAnimationPreset = DissolveAnimationPreset.CLASSIC,
    collapseAfterDissolve: Boolean = true,
    publishGlobalDissolveState: Boolean = true,
    keepInvisibleAfterDissolve: Boolean = false,
    reflowDuringFinalTail: Boolean = false,
    onReflowStarted: () -> Unit = {},
    reverseSweep: Boolean = false,
    originInWindow: () -> Any? = { null },
    content: @Composable () -> Unit,
)

@Composable
fun MaybeDissolvableVideoCard(
    isDissolving: Boolean,
    onDissolveComplete: () -> Unit,
    modifier: Modifier = Modifier,
    cardId: String = "",
    preset: DissolveAnimationPreset = DissolveAnimationPreset.CLASSIC,
    collapseAfterDissolve: Boolean = true,
    publishGlobalDissolveState: Boolean = true,
    keepInvisibleAfterDissolve: Boolean = false,
    reflowDuringFinalTail: Boolean = false,
    onReflowStarted: () -> Unit = {},
    preserveContentLayerWhenIdle: Boolean = false,
    propagateMinConstraints: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (shouldWrapWithDissolveAnimation(isDissolving)) {
        DissolvableVideoCard(
            isDissolving = true,
            onDissolveComplete = onDissolveComplete,
            modifier = modifier,
            cardId = cardId,
            preset = preset,
            collapseAfterDissolve = collapseAfterDissolve,
            publishGlobalDissolveState = publishGlobalDissolveState,
            keepInvisibleAfterDissolve = keepInvisibleAfterDissolve,
            reflowDuringFinalTail = reflowDuringFinalTail,
            onReflowStarted = onReflowStarted,
            content = content,
        )
    } else {
        Box(modifier = modifier, propagateMinConstraints = propagateMinConstraints) {
            if (preserveContentLayerWhenIdle) {
                Box(modifier = Modifier.alpha(1f), propagateMinConstraints = propagateMinConstraints) {
                    content()
                }
            } else {
                content()
            }
        }
    }
}
