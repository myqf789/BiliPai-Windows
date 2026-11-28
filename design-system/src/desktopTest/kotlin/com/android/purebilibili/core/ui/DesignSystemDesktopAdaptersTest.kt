package com.android.purebilibili.core.ui

import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.animation.DampedDragTrackingMode
import com.android.purebilibili.core.ui.animation.resolveDampedDragReleaseTargetIndex
import com.android.purebilibili.core.ui.animation.resolveDampedDragVelocityItemsPerSecond
import com.android.purebilibili.core.ui.animation.shouldEngageHorizontalDrag
import com.android.purebilibili.core.ui.components.AppSingleChoicePopupPress
import com.android.purebilibili.core.ui.components.PlatformPressShader
import com.android.purebilibili.core.ui.effect.resolveDesktopLiquidGlassBackgroundPolicy
import com.android.purebilibili.core.ui.motion.resolveBottomBarMotionSpec
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesignSystemDesktopAdaptersTest {

    @Test
    fun `design system tokens and capabilities resolve cleanly on desktop`() {
        assertEquals(33, defaultPlatformSdkInt())
        assertTrue(supportsPlatformScaffoldHaze())
        assertTrue(supportsPlatformPopupGlass())
        assertTrue(shouldAllowScaffoldHazeEffect(defaultPlatformSdkInt()))
        assertNull(platformNoFontPaddingTextStyle())

        assertTrue(AppSpacingTokens.Medium.value > 0f)
        assertTrue(AppChromeSizeTokens.CompactActionHeight.value > 0f)
        assertEquals(
            AppThemeRenderer.LIQUID_GLASS,
            resolveAppThemeRenderer(AppUiStyle.MIUIX, liquidGlassEnabled = true),
        )
        assertEquals(
            AppThemeRenderer.MATERIAL3,
            resolveAppThemeRenderer(AppUiStyle.MATERIAL3, liquidGlassEnabled = false),
        )
    }

    @Test
    fun `desktop window blur behind and dialog exit adapters enforce win10 zero-overhead rule`() {
        val blurBehindFile = listOf(
            File("src/desktopMain/kotlin/com/android/purebilibili/core/ui/AppWindowBlurBehind.desktop.kt"),
            File("design-system/src/desktopMain/kotlin/com/android/purebilibili/core/ui/AppWindowBlurBehind.desktop.kt"),
        ).first { it.exists() }.readText()
        assertFalse(blurBehindFile.contains("DWMWA_SYSTEMBACKDROP_TYPE"))
        assertFalse(blurBehindFile.contains("FLAG_BLUR_BEHIND"))
        assertFalse(blurBehindFile.contains("RenderEffect"))

        val dialogProps = createPlatformDialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        )
        assertTrue(dialogProps.dismissOnBackPress)
        assertFalse(dialogProps.dismissOnClickOutside)
        assertFalse(dialogProps.usePlatformDefaultWidth)
    }

    @Test
    fun `desktop rich haptic and press shader adapters use safe fallbacks`() {
        val supported = setOf(1, 2, 4, 5, 7, 8)
        val steps = resolveRichHapticSteps(AppRichHapticPattern.TRIPLE_COMPLETE, supported)
        assertEquals(2, steps.size)
        assertTrue(resolveRichHapticSteps(AppRichHapticPattern.SEEK_TICK, emptySet()).isEmpty())

        val pressShader = PlatformPressShader()
        assertFalse(pressShader.isSupported)
    }

    @Test
    fun `desktop single choice popup press honors platform tap timeout and relay lifecycle`() {
        assertEquals(100L, platformTapTimeoutMillis())
        assertEquals(DESKTOP_TAP_TIMEOUT_MS, platformTapTimeoutMillis())

        val press = AppSingleChoicePopupPress()
        var moves = 0
        var releases = 0
        var cancels = 0
        press.attach(object : AppSingleChoicePopupPress.Listener {
            override fun onMove(positionInWindow: androidx.compose.ui.geometry.Offset) { moves++ }
            override fun onRelease(positionInWindow: androidx.compose.ui.geometry.Offset) { releases++ }
            override fun onCancel() { cancels++ }
        })
        press.move(androidx.compose.ui.geometry.Offset(12f, 8f))
        press.release(androidx.compose.ui.geometry.Offset(24f, 16f))
        assertEquals(1, moves)
        assertEquals(1, releases)
        assertEquals(0, cancels)
    }

    @Test
    fun `damped drag animation and desktop liquid glass policy honor motion and power-saving freeze`() {
        assertTrue(shouldEngageHorizontalDrag(horizontalDeltaPx = 24f, verticalDeltaPx = 6f))
        assertFalse(shouldEngageHorizontalDrag(horizontalDeltaPx = 12f, verticalDeltaPx = 20f))
        assertEquals(3f, resolveDampedDragVelocityItemsPerSecond(velocityPxPerSecond = 300f, itemWidthPx = 100f))

        val spec = resolveBottomBarMotionSpec()
        val projected = resolveDampedDragReleaseTargetIndex(
            currentValue = 1.0f,
            velocityPxPerSecond = 900f,
            itemWidthPx = 100f,
            itemCount = 5,
            motionSpec = spec,
        )
        assertTrue(projected in 1..4)
        assertEquals(DampedDragTrackingMode.BILIPAI_SPRING.name, "BILIPAI_SPRING")

        val powerSaving = resolveDesktopLiquidGlassBackgroundPolicy(
            liquidGlassEnabled = false,
            recordingAllowed = true,
            refractIntensity = 0.2f,
        )
        assertFalse(powerSaving.useTranslucentFrost)
        assertFalse(powerSaving.drawSpecularHighlight)

        val playbackFrozen = resolveDesktopLiquidGlassBackgroundPolicy(
            liquidGlassEnabled = true,
            recordingAllowed = false,
            refractIntensity = 0.2f,
        )
        assertTrue(playbackFrozen.useTranslucentFrost)
        assertFalse(playbackFrozen.drawSpecularHighlight)

        val activeGlass = resolveDesktopLiquidGlassBackgroundPolicy(
            liquidGlassEnabled = true,
            recordingAllowed = true,
            refractIntensity = 0.2f,
        )
        assertTrue(activeGlass.useTranslucentFrost)
        assertTrue(activeGlass.drawSpecularHighlight)
    }
}
