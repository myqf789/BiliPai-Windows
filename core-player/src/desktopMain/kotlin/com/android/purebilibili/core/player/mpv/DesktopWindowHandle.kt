package com.android.purebilibili.core.player.mpv

import com.sun.jna.Native
import java.awt.Component

/**
 * Resolves the native Win32 HWND for a displayable AWT [Component] (typically a `Canvas`
 * hosted inside Compose `SwingPanel`) so `libmpv` can render directly via D3D11 zero-copy.
 */
fun resolveAwtComponentWindowHandle(component: Component): Long {
    return if (component.isDisplayable) {
        runCatching { Native.getComponentID(component) }.getOrDefault(0L)
    } else {
        0L
    }
}
