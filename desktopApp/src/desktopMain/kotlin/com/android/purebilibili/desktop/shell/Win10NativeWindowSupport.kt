package com.android.purebilibili.desktop.shell

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.desktop.Win10BuildInfo
import com.android.purebilibili.desktop.Win10Compatibility
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Window

private interface DesktopUser32 : User32 {
    fun ReleaseCapture(): Boolean

    companion object {
        val INSTANCE: DesktopUser32 = Native.load(
            "user32",
            DesktopUser32::class.java,
            W32APIOptions.DEFAULT_OPTIONS,
        )
    }
}

private interface DwmapiLibrary : StdCallLibrary {
    fun DwmSetWindowAttribute(
        hwnd: HWND,
        dwAttribute: Int,
        pvAttribute: Pointer,
        cbAttribute: Int,
    ): Int

    companion object {
        val INSTANCE: DwmapiLibrary? by lazy {
            runCatching {
                Native.load("dwmapi", DwmapiLibrary::class.java, W32APIOptions.DEFAULT_OPTIONS)
            }.getOrNull()
        }
    }
}

data class DwmDarkTitleBarResult(
    val applied: Boolean,
    val attributeUsed: Int?,
    val hresult: Int? = null,
    val reason: String? = null,
)

enum class Win10SnapSide {
    LEFT,
    RIGHT,
}

object Win10NativeWindowSupport {
    private const val WM_NCLBUTTONDOWN = 0x00A1
    private const val HTCAPTION = 2

    fun resolveWindowHandle(window: Window): HWND? {
        if (!window.isDisplayable) return null
        return runCatching {
            val id = Native.getWindowID(window)
            if (id != 0L) HWND(Pointer.createConstant(id)) else null
        }.getOrNull()
    }

    /**
     * Guarded DWM attribute setter that strictly forbids Win11-only backdrop attributes
     * (`DWMWA_SYSTEMBACKDROP_TYPE = 38`, `DWMWA_MICA_EFFECT = 1029`).
     */
    fun setDwmWindowAttributeSafe(
        hwnd: HWND,
        attribute: Int,
        value: Int,
    ): Int {
        require(!Win10Compatibility.isForbiddenWin11DwmAttribute(attribute)) {
            "Win11-only DWM attribute $attribute is strictly forbidden under Win10 policy"
        }
        val dwmapi = DwmapiLibrary.INSTANCE ?: return -1
        val ref = IntByReference(value)
        return dwmapi.DwmSetWindowAttribute(hwnd, attribute, ref.pointer, 4)
    }

    fun applyDarkTitleBar(
        window: Window,
        dark: Boolean,
        buildInfo: Win10BuildInfo = Win10Compatibility.probeWindowsBuildInfo(),
    ): DwmDarkTitleBarResult {
        val attr = Win10Compatibility.resolveDarkModeDwmAttribute(buildInfo)
            ?: return DwmDarkTitleBarResult(
                applied = false,
                attributeUsed = null,
                reason = if (!buildInfo.isWindows) "non-windows" else "build-${buildInfo.buildNumber}-unsupported",
            )
        val hwnd = resolveWindowHandle(window)
            ?: return DwmDarkTitleBarResult(
                applied = false,
                attributeUsed = attr,
                reason = "hwnd-unavailable",
            )
        val hr = runCatching {
            setDwmWindowAttributeSafe(hwnd, attr, if (dark) 1 else 0)
        }.getOrElse {
            return DwmDarkTitleBarResult(
                applied = false,
                attributeUsed = attr,
                reason = it.message ?: "dwm-exception",
            )
        }
        return DwmDarkTitleBarResult(
            applied = hr == 0,
            attributeUsed = attr,
            hresult = hr,
            reason = if (hr == 0) null else "hresult-0x${hr.toUInt().toString(16)}",
        )
    }

    /**
     * Triggers native Win32 caption drag (`ReleaseCapture` + `WM_NCLBUTTONDOWN(HTCAPTION)`),
     * enabling Windows 10 Aero Snap on borderless windows.
     */
    fun beginNativeWindowDrag(
        window: Window,
        isWindows: Boolean = System.getProperty("os.name", "").contains("windows", ignoreCase = true),
    ): Boolean {
        if (!isWindows) return false
        val hwnd = resolveWindowHandle(window) ?: return false
        return runCatching {
            DesktopUser32.INSTANCE.ReleaseCapture()
            User32.INSTANCE.SendMessage(hwnd, WM_NCLBUTTONDOWN, WPARAM(HTCAPTION.toLong()), LPARAM(0L))
            true
        }.getOrDefault(false)
    }

    fun toggleMaximize(windowState: WindowState) {
        windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
            WindowPlacement.Floating
        } else {
            WindowPlacement.Maximized
        }
    }

    fun snapWindow(
        windowState: WindowState,
        side: Win10SnapSide,
        usableBounds: Rectangle = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds,
    ) {
        val halfWidth = (usableBounds.width / 2).coerceAtLeast(360)
        val x = if (side == Win10SnapSide.LEFT) usableBounds.x else usableBounds.x + halfWidth
        windowState.placement = WindowPlacement.Floating
        windowState.position = WindowPosition(x.dp, usableBounds.y.dp)
        windowState.size = DpSize(halfWidth.dp, usableBounds.height.coerceAtLeast(400).dp)
    }
}
