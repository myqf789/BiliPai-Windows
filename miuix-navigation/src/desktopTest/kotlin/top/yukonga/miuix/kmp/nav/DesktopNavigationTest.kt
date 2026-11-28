package top.yukonga.miuix.kmp.nav

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.runTest
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.gesture.WindowNavigationEventBridge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopNavigationTest {

    private sealed interface TestRoute : NavKey {
        data object Home : TestRoute
        data class Detail(val id: String) : TestRoute
        data object Settings : TestRoute
    }

    private object UnitApplier : AbstractApplier<Unit>(Unit) {
        override fun onClear() = Unit
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
    }

    @Test
    fun navControllerManagesBackStackTransitionsOnDesktop() {
        val stack = navBackStackOf(TestRoute.Home)
        val controller = NavController(stack)

        assertEquals(listOf<NavKey>(TestRoute.Home), controller.backStack.toList())
        assertFalse(controller.pop())

        controller.push(TestRoute.Detail("bv1"))
        controller.push(TestRoute.Settings)
        assertEquals(
            listOf<NavKey>(TestRoute.Home, TestRoute.Detail("bv1"), TestRoute.Settings),
            controller.backStack.toList(),
        )

        controller.replace(TestRoute.Detail("bv2"))
        assertEquals(TestRoute.Detail("bv2"), controller.backStack.last())

        controller.popUntil { it == TestRoute.Home }
        assertEquals(listOf<NavKey>(TestRoute.Home), controller.backStack.toList())
        assertFalse(controller.pop())
    }

    @Test
    fun navDisplayEffectsComputesCornerClipAndInputBlockingState() {
        val leadingEffects = NavDisplayEffects(
            enableCornerClip = true,
            cornerClipRadius = 0.dp,
            cornerClipMode = NavCornerClipMode.Leading,
            blockInputDuringTransition = true,
        )
        assertTrue(leadingEffects.shouldClipCornersAt(-0.5f))
        assertFalse(leadingEffects.shouldClipCornersAt(0f))
        assertFalse(leadingEffects.shouldClipCornersAt(0.5f))
        assertTrue(leadingEffects.shouldBlockInputAt(0.25f))
        assertFalse(leadingEffects.shouldBlockInputAt(0f))
        assertFalse(leadingEffects.shouldBlockInputAt(1f))
    }

    @Test
    fun desktopAdaptersProvideZeroCornerRadiusAndNoOpBridge() = runTest {
        val clock = BroadcastFrameClock()
        val recomposer = Recomposer(coroutineContext + clock)
        val composition = Composition(UnitApplier, recomposer)
        var measuredRadius: Dp? = null
        var bridgeInvoked = false
        try {
            composition.setContent {
                measuredRadius = rememberNavSystemCornerRadius()
                WindowNavigationEventBridge()
                bridgeInvoked = true
            }
            assertEquals(0.dp, measuredRadius)
            assertTrue(bridgeInvoked)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }
}
