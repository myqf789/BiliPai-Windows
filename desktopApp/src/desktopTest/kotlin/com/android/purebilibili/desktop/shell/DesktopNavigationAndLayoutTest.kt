package com.android.purebilibili.desktop.shell

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.navigation.SidebarPlacement
import com.android.purebilibili.navigation.AppSystemBackAction
import com.android.purebilibili.navigation.DesktopBackNavigationPolicy
import com.android.purebilibili.navigation3.BiliPaiNavBackStackController
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.DesktopNav3BackDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.event.KeyEvent as AwtKeyEvent

class DesktopNavigationAndLayoutTest {

    @Test
    fun `adaptive layout switches at 960dp dual-pane breakpoint`() {
        val narrow = DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(959.dp)
        assertFalse(narrow.isDualPane)
        assertFalse(narrow.railExpanded)

        val exactBreakpoint = DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(960.dp)
        assertTrue(exactBreakpoint.isDualPane)
        assertEquals(DesktopAdaptiveLayoutPolicy.SIDEBAR_WIDTH_DP, exactBreakpoint.sidebarWidthDp)

        val wide = DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(1366.dp)
        assertTrue(wide.isDualPane)
        assertTrue(wide.railExpanded)
    }

    @Test
    fun `esc and xbutton1 inputs pop backstack and return to home tab before exiting`() {
        assertTrue(DesktopBackNavigationPolicy.isMouseBackButton(DesktopBackNavigationPolicy.AWT_MOUSE_XBUTTON1))
        assertFalse(DesktopBackNavigationPolicy.isMouseBackButton(1))

        assertTrue(
            DesktopBackNavigationPolicy.shouldHandleEscapeKey(
                isTextInputActive = false,
                hasOverlayActive = false,
            )
        )
        assertFalse(
            DesktopBackNavigationPolicy.shouldHandleEscapeKey(
                isTextInputActive = true,
                hasOverlayActive = false,
            )
        )
        assertFalse(
            DesktopBackNavigationPolicy.shouldHandleEscapeKey(
                isTextInputActive = false,
                hasOverlayActive = true,
            )
        )
        assertEquals(
            com.android.purebilibili.navigation.DesktopBackInputSource.ESCAPE_KEY,
            DesktopBackNavigationPolicy.isEscapeOrAltLeftKey(
                awtKeyCode = AwtKeyEvent.VK_ESCAPE,
                altPressed = false,
                ctrlPressed = false,
                metaPressed = false,
                shiftPressed = false,
            ),
        )
        assertEquals(
            com.android.purebilibili.navigation.DesktopBackInputSource.ALT_LEFT,
            DesktopBackNavigationPolicy.isEscapeOrAltLeftKey(
                awtKeyCode = AwtKeyEvent.VK_LEFT,
                altPressed = true,
                ctrlPressed = false,
                metaPressed = false,
                shiftPressed = false,
            ),
        )

        var controller = BiliPaiNavBackStackController(
            backStack = listOf(
                BiliPaiNavKey.MainHost,
                BiliPaiNavKey.Search(keyword = "compose"),
                BiliPaiNavKey.VideoDetail(bvid = "BV1xx411c7mD"),
            )
        )

        val (afterFirstPop, firstResult) = DesktopNav3BackDispatcher.dispatchBack(controller, isOnHomeTab = false)
        assertTrue(firstResult.consumed)
        assertEquals(AppSystemBackAction.NAVIGATE_UP, firstResult.action)
        assertEquals(2, afterFirstPop.backStack.size)
        assertEquals(BiliPaiNavKey.Search(keyword = "compose"), afterFirstPop.currentKey)

        val (afterSecondPop, secondResult) = DesktopNav3BackDispatcher.dispatchBack(afterFirstPop, isOnHomeTab = false)
        assertTrue(secondResult.consumed)
        assertEquals(1, afterSecondPop.backStack.size)
        assertEquals(BiliPaiNavKey.MainHost, afterSecondPop.currentKey)

        var returnedHome = false
        val (_, tabReturnResult) = DesktopNav3BackDispatcher.dispatchBack(
            controller = afterSecondPop,
            isOnHomeTab = false,
            onReturnToHomeTab = { returnedHome = true },
        )
        assertTrue(tabReturnResult.consumed)
        assertEquals(AppSystemBackAction.RETURN_TO_HOME_TAB, tabReturnResult.action)
        assertTrue(returnedHome)

        val (_, rootResult) = DesktopNav3BackDispatcher.dispatchBack(afterSecondPop, isOnHomeTab = true)
        assertFalse(rootResult.consumed)
        assertEquals(AppSystemBackAction.FINISH_ACTIVITY, rootResult.action)
    }

    @Test
    fun `nav keys map cleanly to navigation rail destinations`() {
        assertEquals(
            DesktopNavDestination.HOME,
            DesktopAdaptiveLayoutPolicy.destinationForNavKey(BiliPaiNavKey.MainHost),
        )
        assertEquals(
            DesktopNavDestination.LISTEN_VIDEO,
            DesktopAdaptiveLayoutPolicy.destinationForNavKey(BiliPaiNavKey.ListenVideo),
        )
        assertEquals(
            DesktopNavDestination.SETTINGS,
            DesktopAdaptiveLayoutPolicy.destinationForNavKey(BiliPaiNavKey.Settings),
        )
        assertEquals(
            DesktopNavDestination.PLAYER,
            DesktopAdaptiveLayoutPolicy.destinationForNavKey(BiliPaiNavKey.VideoDetail(bvid = "BV1xx")),
        )

        val defaultTabs = listOf(
            com.android.purebilibili.feature.home.components.BottomNavItem.HOME,
            com.android.purebilibili.feature.home.components.BottomNavItem.DYNAMIC,
            com.android.purebilibili.feature.home.components.BottomNavItem.HISTORY,
            com.android.purebilibili.feature.home.components.BottomNavItem.LISTEN_VIDEO,
            com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE,
        )
        assertEquals(
            com.android.purebilibili.feature.home.components.BottomNavItem.HOME,
            DesktopAdaptiveLayoutPolicy.sidebarItemForNavKey(BiliPaiNavKey.MainHost, defaultTabs),
        )
        assertEquals(
            com.android.purebilibili.feature.home.components.BottomNavItem.HISTORY,
            DesktopAdaptiveLayoutPolicy.sidebarItemForNavKey(BiliPaiNavKey.History, defaultTabs),
        )
        assertEquals(
            com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE,
            DesktopAdaptiveLayoutPolicy.sidebarItemForNavKey(BiliPaiNavKey.Settings, defaultTabs),
        )
        assertEquals(
            BiliPaiNavKey.History,
            DesktopAdaptiveLayoutPolicy.navKeyForSidebarItem(
                com.android.purebilibili.feature.home.components.BottomNavItem.HISTORY,
            ),
        )
    }

    @Test
    fun `navigation layout mode resolves sidebar and dock placements`() {
        val homeSettings = HomeSettings()

        assertEquals(
            DesktopNavigationBarLayoutMode.LEFT_SIDEBAR,
            DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(
                navigationSettings = AppNavigationSettings(
                    tabletUseSidebar = true,
                    sidebarPlacement = SidebarPlacement.Left,
                ),
                homeSettings = homeSettings,
            ),
        )
        assertEquals(
            DesktopNavigationBarLayoutMode.RIGHT_SIDEBAR,
            DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(
                navigationSettings = AppNavigationSettings(
                    tabletUseSidebar = true,
                    sidebarPlacement = SidebarPlacement.Right,
                ),
                homeSettings = homeSettings,
            ),
        )
        assertEquals(
            DesktopNavigationBarLayoutMode.BOTTOM_DOCK,
            DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(
                navigationSettings = AppNavigationSettings(
                    tabletUseSidebar = false,
                    phoneDockPlacement = PhoneDockPlacement.Horizontal,
                ),
                homeSettings = homeSettings,
            ),
        )
        assertEquals(
            DesktopNavigationBarLayoutMode.LEFT_SIDEBAR,
            DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(
                navigationSettings = AppNavigationSettings(
                    tabletUseSidebar = false,
                    phoneDockPlacement = PhoneDockPlacement.Left,
                ),
                homeSettings = homeSettings,
            ),
        )
        assertEquals(
            DesktopNavigationBarLayoutMode.RIGHT_SIDEBAR,
            DesktopAdaptiveLayoutPolicy.resolveNavigationLayoutMode(
                navigationSettings = AppNavigationSettings(
                    tabletUseSidebar = false,
                    phoneDockPlacement = PhoneDockPlacement.Right,
                ),
                homeSettings = homeSettings,
            ),
        )
    }
}
