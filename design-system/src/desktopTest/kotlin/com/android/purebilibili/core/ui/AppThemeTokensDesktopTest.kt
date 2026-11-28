package com.android.purebilibili.core.ui

import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.ACCESSIBLE_TEXT_MIN_CONTRAST
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.calculateContrastRatio
import com.android.purebilibili.core.theme.opaqueCompositeOver
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.core.ui.adaptive.AdaptiveWidthClass
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.resolveDeviceThermalTier
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.resolveBlurBudget
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppThemeTokensDesktopTest {

    @Test
    fun `spacing chrome and motion tokens maintain positive monotonic scales`() {
        assertTrue(AppSpacingTokens.ExtraSmall < AppSpacingTokens.Small)
        assertTrue(AppSpacingTokens.Small < AppSpacingTokens.Medium)
        assertTrue(AppSpacingTokens.Medium < AppSpacingTokens.Large)
        assertTrue(AppChromeSizeTokens.CompactActionHeight.value >= 36f)

        val standard = AppMotionTokens.resolveStandardSpec<Float>(AppUiStyle.MATERIAL3) as TweenSpec<Float>
        val emphasized = AppMotionTokens.resolveEmphasizedSpec<Float>(AppUiStyle.MATERIAL3) as TweenSpec<Float>
        assertTrue(standard.durationMillis > 0)
        assertTrue(emphasized.durationMillis >= standard.durationMillis)
    }

    @Test
    fun `contrast and surface container tokens satisfy accessibility minimum`() {
        val bg = Color(0xFF121212)
        val fg = Color(0xFFEAEAEA)
        val composite = opaqueCompositeOver(fg.copy(alpha = 0.9f), bg)
        assertTrue(calculateContrastRatio(composite, bg) >= ACCESSIBLE_TEXT_MIN_CONTRAST)

        val container = resolveAccessibleContainerColors(
            containerColor = Color(0xFF1E1E1E),
            contentColor = Color(0xFF333333),
            backgroundColor = bg,
            fallbackContentColors = listOf(Color.White, Color.Black),
        )
        assertTrue(calculateContrastRatio(container.contentColor, container.containerColor) >= ACCESSIBLE_TEXT_MIN_CONTRAST)
    }

    @Test
    fun `shape and thermal blur policies degrade cleanly under power saving`() {
        val m3Shape = AppShapes.resolveContainerShape(
            level = ContainerLevel.Card,
            uiStyle = AppUiStyle.MATERIAL3,
            liquidGlassEnabled = false,
        )
        val miuixShape = AppShapes.resolveContainerShape(
            level = ContainerLevel.Card,
            uiStyle = AppUiStyle.MIUIX,
            liquidGlassEnabled = false,
        )
        assertTrue(m3Shape != miuixShape)

        val elevated = resolveDeviceThermalTier(thermalStatus = 0, powerSaveMode = true)
        assertEquals(DeviceThermalTier.ELEVATED, elevated)

        val lowBudget = resolveBlurBudget(
            surfaceType = BlurSurfaceType.HEADER,
            motionTier = MotionTier.Reduced,
            isScrolling = false,
            isTransitionRunning = false,
            forceLowBudget = true,
        )
        assertEquals(0, lowBudget.maxBlurLevel)
        assertFalse(lowBudget.allowRealtime)
        assertEquals(AdaptiveWidthClass.Expanded, AdaptiveWidthClass.Expanded)
    }
}
