package com.android.purebilibili.desktop.shell

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.desktop.Win10BuildInfo
import com.android.purebilibili.desktop.Win10Compatibility
import com.sun.jna.CallbackReference
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Window
import java.util.concurrent.ConcurrentHashMap

@Structure.FieldOrder("cxLeftWidth", "cxRightWidth", "cyTopHeight", "cyBottomHeight")
class DwmMargins(
    @JvmField var cxLeftWidth: Int = 0,
    @JvmField var cxRightWidth: Int = 0,
    @JvmField var cyTopHeight: Int = 0,
    @JvmField var cyBottomHeight: Int = 0,
) : Structure()

private interface DesktopUser32 : User32 {
    fun ReleaseCapture(): Boolean
    fun IsZoomed(hWnd: HWND): Boolean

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

    fun DwmExtendFrameIntoClientArea(
        hwnd: HWND,
        pMarInset: DwmMargins,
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

enum class Win10EdgeSnapTarget {
    NONE,
    LEFT,
    RIGHT,
    MAXIMIZE,
}

private data class AeroSnapSubclassRecord(
    val previousWndProc: Pointer,
    val wndProc: WinUser.WindowProc,
)

object Win10NativeWindowSupport {
    private const val WM_GETMINMAXINFO = 0x0024
    private const val WM_NCDESTROY = 0x0082
    private const val WM_NCCALCSIZE = 0x0083
    private const val WM_NCHITTEST = 0x0084
    private const val WM_NCLBUTTONDOWN = 0x00A1
    private const val GWLP_WNDPROC = -4
    private const val SM_CYSIZEFRAME = 33
    private const val HTCAPTION = 2
    private const val HTLEFT = 10
    private const val HTRIGHT = 11
    private const val HTTOP = 12
    private const val HTTOPLEFT = 13
    private const val HTTOPRIGHT = 14
    private const val HTBOTTOM = 15
    private const val HTBOTTOMLEFT = 16
    private const val HTBOTTOMRIGHT = 17

    private val aeroSnapSubclasses = ConcurrentHashMap<Long, AeroSnapSubclassRecord>()

    fun isWindowsHost(): Boolean =
        System.getProperty("os.name", "").contains("windows", ignoreCase = true)

    fun resolveBorderHitTestCode(
        cursorX: Int,
        cursorY: Int,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        borderPx: Int = 8,
    ): Int? {
        if (right <= left || bottom <= top) return null
        val inset = borderPx.coerceAtLeast(4)
        val onLeft = cursorX in left until (left + inset)
        val onRight = cursorX in (right - inset) until right
        val onTop = cursorY in top until (top + inset)
        val onBottom = cursorY in (bottom - inset) until bottom
        return when {
            onTop && onLeft -> HTTOPLEFT
            onTop && onRight -> HTTOPRIGHT
            onBottom && onLeft -> HTBOTTOMLEFT
            onBottom && onRight -> HTBOTTOMRIGHT
            onLeft -> HTLEFT
            onRight -> HTRIGHT
            onTop -> HTTOP
            onBottom -> HTBOTTOM
            else -> null
        }
    }

    fun resolveWindowEdgeSnapTarget(
        cursorX: Int,
        cursorY: Int,
        usableBounds: Rectangle,
        edgeThresholdPx: Int = 12,
    ): Win10EdgeSnapTarget {
        if (usableBounds.width <= 0 || usableBounds.height <= 0) return Win10EdgeSnapTarget.NONE
        val threshold = edgeThresholdPx.coerceAtLeast(4)
        return when {
            cursorX <= usableBounds.x + threshold -> Win10EdgeSnapTarget.LEFT
            cursorX >= usableBounds.x + usableBounds.width - threshold -> Win10EdgeSnapTarget.RIGHT
            cursorY <= usableBounds.y + threshold -> Win10EdgeSnapTarget.MAXIMIZE
            else -> Win10EdgeSnapTarget.NONE
        }
    }

    /**
     * Enables native Windows 10 Aero Snap, edge resizing, taskbar-aware maximize bounds, and DWM
     * borderless drop-shadow on undecorated Compose windows (`WS_THICKFRAME | WS_CAPTION |
     * WS_MAXIMIZEBOX | WS_MINIMIZEBOX` + custom `WM_NCCALCSIZE` / `WM_NCHITTEST` / `WM_GETMINMAXINFO`).
     */
    fun installBorderlessAeroSnap(
        window: Window,
        borderPx: Int = 8,
        isWindows: Boolean = isWindowsHost(),
    ): Boolean {
        if (!isWindows) return false
        val hwnd = resolveWindowHandle(window) ?: return false
        val hwndKey = Pointer.nativeValue(hwnd.pointer)
        if (aeroSnapSubclasses.containsKey(hwndKey)) return true

        return runCatching {
            val currentStyle = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_STYLE)
            val snapStyle = currentStyle or
                WinUser.WS_THICKFRAME or
                WinUser.WS_CAPTION or
                WinUser.WS_MAXIMIZEBOX or
                WinUser.WS_MINIMIZEBOX
            User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_STYLE, snapStyle)

            lateinit var prevProc: Pointer
            val wndProc = WinUser.WindowProc { hWnd, uMsg, wParam, lParam ->
                when (uMsg) {
                    WM_NCCALCSIZE -> {
                        if (wParam.toInt() != 0 && lParam.toLong() != 0L) {
                            if (DesktopUser32.INSTANCE.IsZoomed(hWnd)) {
                                val paddedBorder = User32.INSTANCE.GetSystemMetrics(WinUser.SM_CXPADDEDBORDER)
                                val frameX = User32.INSTANCE.GetSystemMetrics(WinUser.SM_CXSIZEFRAME) + paddedBorder
                                val frameY = User32.INSTANCE.GetSystemMetrics(SM_CYSIZEFRAME) + paddedBorder
                                val rectPtr = Pointer.createConstant(lParam.toLong())
                                rectPtr.setInt(0L, rectPtr.getInt(0L) + frameX)
                                rectPtr.setInt(4L, rectPtr.getInt(4L) + frameY)
                                rectPtr.setInt(8L, rectPtr.getInt(8L) - frameX)
                                rectPtr.setInt(12L, rectPtr.getInt(12L) - frameY)
                            }
                            LRESULT(0)
                        } else {
                            User32.INSTANCE.CallWindowProc(prevProc, hWnd, uMsg, wParam, lParam)
                        }
                    }

                    WM_GETMINMAXINFO -> {
                        User32.INSTANCE.CallWindowProc(prevProc, hWnd, uMsg, wParam, lParam)
                        if (lParam.toLong() != 0L) {
                            val monitor = User32.INSTANCE.MonitorFromWindow(
                                hWnd,
                                WinUser.MONITOR_DEFAULTTONEAREST,
                            )
                            val monitorInfo = WinUser.MONITORINFO().apply { cbSize = size() }
                            if (monitor != null && User32.INSTANCE.GetMonitorInfo(monitor, monitorInfo).booleanValue()) {
                                val work = monitorInfo.rcWork
                                val mon = monitorInfo.rcMonitor
                                val infoPtr = Pointer.createConstant(lParam.toLong())
                                // MINMAXINFO offsets: ptMaxSize (8, 12), ptMaxPosition (16, 20)
                                infoPtr.setInt(8L, (work.right - work.left).coerceAtLeast(320))
                                infoPtr.setInt(12L, (work.bottom - work.top).coerceAtLeast(240))
                                infoPtr.setInt(16L, work.left - mon.left)
                                infoPtr.setInt(20L, work.top - mon.top)
                            }
                        }
                        LRESULT(0)
                    }

                    WM_NCHITTEST -> {
                        if (!DesktopUser32.INSTANCE.IsZoomed(hWnd)) {
                            val winRect = RECT()
                            if (User32.INSTANCE.GetWindowRect(hWnd, winRect)) {
                                val rawCoords = lParam.toInt()
                                val cursorX = (rawCoords shl 16) shr 16
                                val cursorY = rawCoords shr 16
                                val hit = resolveBorderHitTestCode(
                                    cursorX = cursorX,
                                    cursorY = cursorY,
                                    left = winRect.left,
                                    top = winRect.top,
                                    right = winRect.right,
                                    bottom = winRect.bottom,
                                    borderPx = borderPx,
                                )
                                if (hit != null) {
                                    return@WindowProc LRESULT(hit.toLong())
                                }
                            }
                        }
                        User32.INSTANCE.CallWindowProc(prevProc, hWnd, uMsg, wParam, lParam)
                    }

                    WM_NCDESTROY -> {
                        aeroSnapSubclasses.remove(hwndKey)
                        User32.INSTANCE.CallWindowProc(prevProc, hWnd, uMsg, wParam, lParam)
                    }

                    else -> User32.INSTANCE.CallWindowProc(prevProc, hWnd, uMsg, wParam, lParam)
                }
            }

            val procPtr = CallbackReference.getFunctionPointer(wndProc)
            prevProc = User32.INSTANCE.SetWindowLongPtr(hwnd, GWLP_WNDPROC, procPtr)
            aeroSnapSubclasses[hwndKey] = AeroSnapSubclassRecord(prevProc, wndProc)

            User32.INSTANCE.SetWindowPos(
                hwnd,
                null,
                0,
                0,
                0,
                0,
                WinUser.SWP_NOMOVE or
                    WinUser.SWP_NOSIZE or
                    WinUser.SWP_NOZORDER or
                    WinUser.SWP_FRAMECHANGED,
            )
            runCatching {
                DwmapiLibrary.INSTANCE?.DwmExtendFrameIntoClientArea(
                    hwnd,
                    DwmMargins(0, 0, 0, 1),
                )
            }
            true
        }.getOrDefault(false)
    }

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
