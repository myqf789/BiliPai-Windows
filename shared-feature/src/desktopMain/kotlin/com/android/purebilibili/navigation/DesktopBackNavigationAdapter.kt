// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation

import java.awt.event.KeyEvent as AwtKeyEvent
import java.awt.event.MouseEvent as AwtMouseEvent

enum class DesktopBackInputSource {
    ESCAPE_KEY,
    MOUSE_XBUTTON1,
    ALT_LEFT,
}

data class DesktopBackDispatchResult(
    val consumed: Boolean,
    val action: AppSystemBackAction?,
    val remainingStackSize: Int,
)

object DesktopBackNavigationPolicy {
    /** AWT reports Win32 XBUTTON1 (browser/navigation back side button) as button 4. */
    const val AWT_MOUSE_XBUTTON1: Int = 4

    fun isMouseBackButton(awtButton: Int): Boolean = awtButton == AWT_MOUSE_XBUTTON1

    fun isMouseBackEvent(event: AwtMouseEvent?): Boolean {
        if (event == null) return false
        return isMouseBackButton(event.button)
    }

    fun shouldHandleEscapeKey(
        isTextInputActive: Boolean,
        hasOverlayActive: Boolean,
        ctrlOrAltOrMetaPressed: Boolean = false,
        shiftPressed: Boolean = false,
    ): Boolean {
        if (isTextInputActive || hasOverlayActive) return false
        if (ctrlOrAltOrMetaPressed || shiftPressed) return false
        return true
    }

    fun isEscapeOrAltLeftKey(
        awtKeyCode: Int,
        altPressed: Boolean,
        ctrlPressed: Boolean,
        metaPressed: Boolean,
        shiftPressed: Boolean,
    ): DesktopBackInputSource? {
        if (ctrlPressed || metaPressed || shiftPressed) return null
        return when {
            awtKeyCode == AwtKeyEvent.VK_ESCAPE && !altPressed -> DesktopBackInputSource.ESCAPE_KEY
            awtKeyCode == AwtKeyEvent.VK_LEFT && altPressed -> DesktopBackInputSource.ALT_LEFT
            else -> null
        }
    }

    fun resolveBackAction(
        stackSize: Int,
        isOnHomeTab: Boolean,
    ): AppSystemBackAction = when {
        stackSize > 1 -> AppSystemBackAction.NAVIGATE_UP
        !isOnHomeTab -> AppSystemBackAction.RETURN_TO_HOME_TAB
        else -> AppSystemBackAction.FINISH_ACTIVITY
    }
}
