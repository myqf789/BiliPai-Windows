package com.android.purebilibili.core.bridge

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.android.purebilibili.core.ui.components.AppTabRowIndicatorPresentation
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.concurrent.Volatile

data class ImmersiveTopBarRenderRequest(
    val backdrop: Backdrop?,
    val enabled: Boolean,
    val headerBlurActive: Boolean = false,
    val liquidGlassActive: Boolean = false,
    val modifier: Modifier = Modifier,
    val surfaceColor: Color,
    val fadeEnabled: Boolean? = null,
    val extendBelowBounds: Boolean = false,
    val opaqueBackgroundFallback: Boolean = true,
    val progressiveCompositeEnabled: Boolean = true,
    val iconSurfaceColor: Color = Color.Transparent,
    val content: @Composable () -> Unit,
)

data class LiquidSegmentedControlRenderRequest(
    val items: List<String>,
    val selectedIndex: Int,
    val onSelected: (Int) -> Unit,
    val modifier: Modifier = Modifier,
    val scrollState: ScrollState? = null,
    val enabled: Boolean = true,
    val itemWidth: Dp? = null,
    val height: Dp,
    val indicatorHeight: Dp,
    val labelFontSize: TextUnit = TextUnit.Unspecified,
    val allowNativeLabelOverflow: Boolean = false,
    val liquidGlassEffectsEnabled: Boolean = true,
    val dragSelectionEnabled: Boolean = true,
    val preferInlineContentStyle: Boolean = false,
    val forceEqualWidth: Boolean = false,
    val compactMiuixWhenTwoOptions: Boolean = true,
    val nativeIndicatorPresentation: AppTabRowIndicatorPresentation = AppTabRowIndicatorPresentation.UNDERLINE,
    val miuixBackdrop: Backdrop? = null,
    val tapPressRefractionEnabled: Boolean = true,
    val containerColorOverride: Color? = null,
    val indicatorPositionProvider: (() -> Float)? = null,
    val onIndicatorPositionChanged: ((Float) -> Unit)? = null,
    val onIndicatorDragStateChanged: ((Boolean) -> Unit)? = null,
    val isScrollInProgressProvider: () -> Boolean = { false },
    val externalPagerMotionEffectsEnabled: Boolean = false,
    val isPagerDraggingProvider: (() -> Boolean)? = null,
    val pagerTargetPositionProvider: (() -> Float)? = null,
    val centerGlassContent: Boolean = false,
    val liquidGlassAdaptIndicatorToLabel: Boolean = true,
    val liquidGlassAlignShellStart: Boolean = false,
    val liquidGlassLabelHorizontalPadding: Dp? = null,
    val liquidGlassMeasurementLabels: List<String>? = null,
    val liquidGlassAnimateLabelWidthChanges: Boolean = false,
    val centerNativeContent: Boolean = false,
)

/**
 * Decouples `core/ui` (`ImmersiveAppScaffold`, `AppLiquidAwareTabRow`, `LiquidDockViewport`) from
 * `feature/home/components` liquid-glass and progressive-blur renderers while preserving identical
 * `:app` and future desktop rendering.
 */
object CoreChromeRenderHooks {
    @Volatile
    var shouldUseProgressiveTopBlur: (enabled: Boolean, hasBackdrop: Boolean) -> Boolean =
        { enabled, hasBackdrop -> enabled && hasBackdrop }

    @Volatile
    var renderImmersiveTopBar: (@Composable (ImmersiveTopBarRenderRequest) -> Unit)? = null

    @Volatile
    var resolveFloatingDockVerticalOverflowDp: (
        shellHeightDp: Float,
        requestedIndicatorHeightDp: Float,
        indicatorWidthDp: Float,
    ) -> Float = { _, _, _ -> 16f }

    @Volatile
    var resolveHomeTopDockMinimumSlotWidth: (
        shellHeight: Dp,
        contentMinWidth: Dp,
        liquidGlassEnabled: Boolean,
    ) -> Dp = { shellHeight, contentMinWidth, liquidGlassEnabled ->
        if (liquidGlassEnabled) maxOf(contentMinWidth, shellHeight * 1.15f) else contentMinWidth
    }

    @Volatile
    var renderLiquidSegmentedControl: (@Composable (LiquidSegmentedControlRenderRequest) -> Unit)? = null
}
