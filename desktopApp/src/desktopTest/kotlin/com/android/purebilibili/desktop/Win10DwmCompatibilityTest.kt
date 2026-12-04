package com.android.purebilibili.desktop

import com.android.purebilibili.desktop.shell.Win10NativeWindowSupport
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.WinDef.HWND
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Win10DwmCompatibilityTest {

    @Test
    fun `win10 1903 build 18362 selects legacy immersive dark mode attribute 19`() {
        val policy = Win10Compatibility.resolveRuntimePolicy(
            osName = "Windows 10",
            osVersion = "10.0",
            osArch = "amd64",
            registryBuildNumber = "18362",
        )
        assertTrue(policy.isWindows)
        assertTrue(policy.buildInfo.isWin10_1903OrNewer)
        assertFalse(policy.buildInfo.isWin10_20H1OrNewer)
        assertFalse(policy.buildInfo.isWin11OrNewer)
        assertEquals(Win10Compatibility.DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1, policy.darkTitleBarDwmAttribute)
        assertFalse(policy.enableWin11MicaBackdrop)
        assertEquals("DIRECT3D", policy.skikoRenderApi)
    }

    @Test
    fun `win10 22H2 build 19045 selects standard immersive dark mode attribute 20`() {
        val policy = Win10Compatibility.resolveRuntimePolicy(
            osName = "Windows 10",
            osVersion = "10.0.19045",
            osArch = "amd64",
            registryBuildNumber = "19045",
        )
        assertTrue(policy.buildInfo.isWin10_1903OrNewer)
        assertTrue(policy.buildInfo.isWin10_20H1OrNewer)
        assertTrue(policy.buildInfo.isWin10_22H2OrNewer)
        assertFalse(policy.buildInfo.isWin11OrNewer)
        assertEquals(Win10Compatibility.DWMWA_USE_IMMERSIVE_DARK_MODE, policy.darkTitleBarDwmAttribute)
        assertFalse(policy.enableWin11MicaBackdrop)
    }

    @Test
    fun `older win10 build below 18362 and non-windows gracefully skip dark dwm attribute`() {
        val oldWin10 = Win10Compatibility.resolveRuntimePolicy(
            osName = "Windows 10",
            osVersion = "10.0",
            osArch = "amd64",
            registryBuildNumber = "17763",
        )
        assertFalse(oldWin10.buildInfo.isWin10_1903OrNewer)
        assertNull(oldWin10.darkTitleBarDwmAttribute)
        assertFalse(oldWin10.enableWin11MicaBackdrop)

        val linux = Win10Compatibility.resolveRuntimePolicy(
            osName = "Linux",
            osVersion = "6.1",
            osArch = "amd64",
            registryBuildNumber = "",
        )
        assertFalse(linux.isWindows)
        assertNull(linux.darkTitleBarDwmAttribute)
        assertFalse(linux.enableWin11MicaBackdrop)
    }

    @Test
    fun `win11 mica and systembackdrop dwm attributes are strictly forbidden`() {
        assertTrue(Win10Compatibility.isForbiddenWin11DwmAttribute(Win10Compatibility.DWMWA_SYSTEMBACKDROP_TYPE))
        assertTrue(Win10Compatibility.isForbiddenWin11DwmAttribute(Win10Compatibility.DWMWA_MICA_EFFECT))
        assertFalse(Win10Compatibility.isForbiddenWin11DwmAttribute(Win10Compatibility.DWMWA_USE_IMMERSIVE_DARK_MODE))

        val dummyHwnd = HWND(Pointer.createConstant(1L))
        assertThrows(IllegalArgumentException::class.java) {
            Win10NativeWindowSupport.setDwmWindowAttributeSafe(
                hwnd = dummyHwnd,
                attribute = Win10Compatibility.DWMWA_SYSTEMBACKDROP_TYPE,
                value = 2,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            Win10NativeWindowSupport.setDwmWindowAttributeSafe(
                hwnd = dummyHwnd,
                attribute = Win10Compatibility.DWMWA_MICA_EFFECT,
                value = 1,
            )
        }
    }
}
