package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.util.AppHingeOrientation

@Immutable
class FoldableHingeMotionController(
    val progressState: State<Float>,
    val rootFrostedEffectActiveProvider: () -> Boolean,
)

val LocalFoldableHingeParallaxMotion =
    staticCompositionLocalOf<FoldableHingeMotionController?> { null }

@Composable
actual fun Modifier.foldableHingePaneParallax(
    side: FoldableHingePaneSide,
    enabled: Boolean,
    isDualPane: Boolean,
    hingeOrientation: AppHingeOrientation,
): Modifier {
    val active = shouldApplyFoldableHingePaneParallax(
        enabled = enabled,
        isDualPane = isDualPane,
        hingeOrientation = hingeOrientation,
        side = side,
    )
    if (!active) return this
    val motionState = LocalFoldableHingeParallaxMotion.current ?: return this
    return this.graphicsLayer {
        val progress = motionState.progressState.value
        if (progress <= 0.001f) {
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            translationY = 0f
            rotationX = 0f
            rotationY = 0f
            return@graphicsLayer
        }
        val transform = resolveFoldableHingePaneTransform(
            progress = progress,
            side = side,
            rootFrostedEffectActive = motionState.rootFrostedEffectActiveProvider(),
        )
        transformOrigin = when (side) {
            FoldableHingePaneSide.Start -> TransformOrigin(1f, 0.5f)
            FoldableHingePaneSide.End -> TransformOrigin(0f, 0.5f)
            FoldableHingePaneSide.Top -> TransformOrigin(0.5f, 1f)
            FoldableHingePaneSide.Bottom -> TransformOrigin(0.5f, 0f)
        }
        cameraDistance = 16f * density
        scaleX = transform.scale
        scaleY = transform.scale
        translationX = transform.translationXDp * density
        translationY = transform.translationYDp * density
        rotationX = transform.rotationXDegrees
        rotationY = transform.rotationYDegrees
    }
}

@Composable
actual fun Modifier.foldableHingeDockParallax(
    enabled: Boolean,
): Modifier {
    if (!enabled) return this
    val motionState = LocalFoldableHingeParallaxMotion.current ?: return this
    return this.graphicsLayer {
        val progress = motionState.progressState.value
        if (progress <= 0.001f) {
            scaleX = 1f
            scaleY = 1f
            translationY = 0f
            alpha = 1f
            return@graphicsLayer
        }
        val transform = resolveFoldableHingeDockTransform(progress = progress)
        transformOrigin = TransformOrigin(0.5f, 1f)
        scaleX = transform.scale
        scaleY = transform.scale
        translationY = transform.translationYDp * density
        alpha = transform.alpha
    }
}
