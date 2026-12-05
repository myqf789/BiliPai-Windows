package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.BottomBarLiquidGlassPreset
import com.android.purebilibili.core.store.LiquidGlassStyle
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.OpticalContrastPalette
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.feature.home.HomeVisualPalette
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.blur as miuixBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop as miuixDrawBackdrop

internal fun resolveHomeSkinTopTabContentColor(
    topAtmosphereTint: Color,
    explicitForegroundTint: Color = Color.Unspecified,
    colorMode: String? = null,
    hasTopAtmosphereImage: Boolean = false,
    darkTheme: Boolean = false
): Color {
    if (explicitForegroundTint != Color.Unspecified) {
        return explicitForegroundTint.copy(alpha = 0.96f)
    }
    when (colorMode?.trim()?.lowercase()) {
        "light" -> return HomeVisualPalette.IosDarkChrome.copy(alpha = 0.96f)
        "dark" -> return OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    }
    if (hasTopAtmosphereImage && darkTheme && topAtmosphereTint.luminance() < 0.55f) {
        return OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    }
    return if (topAtmosphereTint.luminance() < 0.68f) {
        OpticalContrastPalette.Highlight.copy(alpha = 0.98f)
    } else {
        HomeVisualPalette.IosDarkChrome.copy(alpha = 0.96f)
    }
}

internal fun resolveHomeSkinTopTabUnselectedContentColor(contentColor: Color): Color =
    contentColor.copy(alpha = if (contentColor.luminance() > 0.5f) 0.84f else 0.78f)

internal fun resolveHomeSkinTopTabIndicatorColor(contentColor: Color): Color =
    contentColor.copy(alpha = maxOf(contentColor.alpha, 0.92f))

internal fun resolveHomeSkinTopTabRowHeight(): Dp = AppSpacingTokens.TripleExtraLarge - AppSpacingTokens.Micro

internal enum class HomeTopChromeRenderMode {
    PLAIN,
    BLUR,
    LIQUID_GLASS_HAZE,
    LIQUID_GLASS_BACKDROP
}

internal enum class HomeTopChromeSurfaceTreatment {
    STRUCTURED_GLASS,
    FLAT_GLASS
}

/** 与底栏红点共用哨兵值：-1 表示"有未读但不显示数字"。 */
internal const val HOME_TOP_RIGHT_BADGE_DOT = -1

internal data class HomeTopRightUnreadBadgeLayout(
    val offsetX: Dp,
    val offsetY: Dp,
    val reservedEndWidth: Dp,
    val minWidth: Dp,
    val minHeight: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp
)

internal fun resolveHomeTopRightUnreadBadgeLayout(): HomeTopRightUnreadBadgeLayout {
    return HomeTopRightUnreadBadgeLayout(
        offsetX = AppSpacingTokens.None,
        offsetY = AppSpacingTokens.None,
        reservedEndWidth = AppSpacingTokens.Small + AppSpacingTokens.Micro / 2,
        minWidth = AppSpacingTokens.Large + AppSpacingTokens.Micro,
        minHeight = AppSpacingTokens.Large + AppSpacingTokens.Micro,
        horizontalPadding = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro / 2,
        verticalPadding = AppSpacingTokens.Micro / 2
    )
}

internal fun resolveHomeTopBlurSurfaceType(
    renderMode: HomeTopChromeRenderMode
): BlurSurfaceType {
    return when (renderMode) {
        HomeTopChromeRenderMode.BLUR -> BlurSurfaceType.HEADER
        else -> BlurSurfaceType.HEADER
    }
}

private data class HomeTopChromeSurfaceStyle(
    val blurSurfaceType: BlurSurfaceType,
    val preferFlatGlass: Boolean,
    val depthEffect: Boolean,
    val refractionAmountScrollMultiplier: Float,
    val refractionAmountScrollCap: Float,
    val surfaceAlphaScrollMultiplier: Float,
    val surfaceAlphaScrollCap: Float,
    val darkThemeWhiteOverlayMultiplier: Float,
    val useTuningSurfaceAlpha: Boolean,
    val hazeBackgroundAlphaMultiplier: Float
)

private data class HomeTopChromeBackdropSpec(
    val refractionAmount: Float,
    val surfaceAlpha: Float,
    val whiteOverlayAlpha: Float
)

private fun resolveHomeTopChromeBackdropSpec(
    tuning: LiquidGlassTuning,
    scrollOffset: Float,
    isDarkTheme: Boolean,
    style: HomeTopChromeSurfaceStyle
): HomeTopChromeBackdropSpec {
    val refractionAmount = if (tuning.scrollCoupledRefractionAmount > 0f) {
        tuning.refractionAmount + (
            scrollOffset * style.refractionAmountScrollMultiplier * tuning.scrollCoupledRefractionAmount
        ).coerceIn(0f, style.refractionAmountScrollCap * tuning.scrollCoupledRefractionAmount)
    } else {
        tuning.refractionAmount
    }
    val surfaceAlpha = if (tuning.scrollCoupledRefractionAmount > 0f) {
        tuning.surfaceAlpha + (
            scrollOffset * style.surfaceAlphaScrollMultiplier * tuning.scrollCoupledRefractionAmount
        ).coerceIn(0f, style.surfaceAlphaScrollCap * tuning.scrollCoupledRefractionAmount)
    } else {
        tuning.surfaceAlpha
    }
    val whiteOverlayAlpha = if (isDarkTheme) {
        tuning.whiteOverlayAlpha * style.darkThemeWhiteOverlayMultiplier
    } else {
        tuning.whiteOverlayAlpha
    }
    return HomeTopChromeBackdropSpec(
        refractionAmount = refractionAmount,
        surfaceAlpha = surfaceAlpha,
        whiteOverlayAlpha = whiteOverlayAlpha
    )
}

private fun resolveHomeTopChromeSurfaceColor(
    surfaceColor: Color,
    backdropSpec: HomeTopChromeBackdropSpec,
    style: HomeTopChromeSurfaceStyle
): Color {
    return if (style.useTuningSurfaceAlpha) {
        surfaceColor.copy(alpha = backdropSpec.surfaceAlpha)
    } else {
        surfaceColor
    }
}

@Composable
internal fun Modifier.homeTopChromeSurface(
    renderMode: HomeTopChromeRenderMode,
    shape: Shape,
    surfaceColor: Color,
    hazeState: HazeState?,
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    liquidStyle: LiquidGlassStyle,
    liquidGlassTuning: LiquidGlassTuning? = null,
    liquidGlassPreset: BottomBarLiquidGlassPreset = BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    motionTier: MotionTier,
    isScrolling: Boolean,
    isTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    useProgressiveTopBlur: Boolean = false,
    useProgressiveTopFade: Boolean = false,
    preferFlatGlass: Boolean = false,
    darkThemeWhiteOverlayMultiplier: Float = 0.86f
): Modifier {
    val isLiquidGlassMode = renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP ||
        renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_HAZE
    if (isLiquidGlassMode && !useProgressiveTopBlur && !useProgressiveTopFade) {
        return this.homeTopBottomBarMatchedSurface(
            renderMode = renderMode,
            shape = shape,
            hazeState = hazeState,
            miuixBackdrop = miuixBackdrop,
            liquidGlassStyle = liquidStyle,
            liquidGlassTuning = liquidGlassTuning,
            liquidGlassPreset = liquidGlassPreset,
            motionTier = motionTier,
            isTransitionRunning = isTransitionRunning,
            forceLowBlurBudget = forceLowBlurBudget,
            drawShellLens = false,
            isScrolling = isScrolling
        )
    }

    return when (renderMode) {
        HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP,
        HomeTopChromeRenderMode.LIQUID_GLASS_HAZE -> {
            this
                .biliPaiProgressiveTopBlur(
                    backdrop = miuixBackdrop,
                    enabled = useProgressiveTopBlur,
                    shape = shape,
                    blurRadiusDp = liquidGlassTuning?.progressiveBlurRadius
                        ?: BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP,
                    gradient = ProgressiveBlur.Top.copy(
                        startFraction = liquidGlassTuning?.progressiveBlurStartFraction ?: 0f,
                        endFraction = liquidGlassTuning?.progressiveBlurEndFraction
                            ?: ProgressiveBlur.Top.endFraction,
                        curve = liquidGlassTuning?.progressiveBlurCurve
                            ?: BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE,
                    ),
                )
                .background(if (useProgressiveTopBlur || useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }

        HomeTopChromeRenderMode.BLUR -> {
            val isProgressiveBlurActive = shouldUseBiliPaiProgressiveTopBlur(
                enabled = useProgressiveTopBlur,
                hasBackdrop = miuixBackdrop != null,
            )
            this
                .then(
                    if (isProgressiveBlurActive) {
                        Modifier.biliPaiProgressiveTopBlur(
                            backdrop = miuixBackdrop,
                            enabled = true,
                            shape = shape,
                            blurRadiusDp = liquidGlassTuning?.progressiveBlurRadius
                                ?: BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP,
                            gradient = ProgressiveBlur.Top.copy(
                                startFraction = liquidGlassTuning?.progressiveBlurStartFraction ?: 0f,
                                endFraction = liquidGlassTuning?.progressiveBlurEndFraction
                                    ?: ProgressiveBlur.Top.endFraction,
                                curve = liquidGlassTuning?.progressiveBlurCurve
                                    ?: BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE,
                            ),
                        )
                    } else if (miuixBackdrop != null && !useProgressiveTopFade &&
                        !isLowBlurBudgetForced(forceLowBlurBudget)
                    ) {
                        val density = LocalDensity.current
                        val blurRadiusPx = with(density) { 25.dp.toPx() }
                        val shapeBlock = remember(shape) { { shape } }
                        remember(miuixBackdrop, shapeBlock, blurRadiusPx) {
                            Modifier.miuixDrawBackdrop(
                                backdrop = miuixBackdrop,
                                shape = shapeBlock,
                                effects = { miuixBlur(blurRadiusPx, blurRadiusPx) },
                            )
                        }
                    } else if (hazeState != null && !useProgressiveTopFade) {
                        Modifier.unifiedBlur(
                            hazeState = hazeState,
                            shape = shape,
                            surfaceType = resolveHomeTopBlurSurfaceType(renderMode),
                            motionTier = motionTier,
                            isScrolling = isScrolling,
                            isTransitionRunning = isTransitionRunning,
                            forceLowBudget = forceLowBlurBudget
                        )
                    } else {
                        Modifier
                    }
                )
                .background(if (isProgressiveBlurActive || useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }

        HomeTopChromeRenderMode.PLAIN -> {
            this.background(if (useProgressiveTopFade) Color.Transparent else surfaceColor, shape)
        }
    }
}

/**
 * 布局阶段读取实时高度的高度带（顶栏保护层 / 皮肤头）。与 `.height()` 约束语义
 * 一致（固定高、受父约束钳制），但高度逐帧变化只重排不重组。
 */
internal fun Modifier.homeHeaderDeferredHeight(
    heightProvider: () -> Dp,
): Modifier = layout { measurable, constraints ->
    val target = heightProvider().roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(
        constraints.copy(minHeight = target, maxHeight = target)
    )
    layout(placeable.width, target) {
        placeable.place(0, 0)
    }
}
