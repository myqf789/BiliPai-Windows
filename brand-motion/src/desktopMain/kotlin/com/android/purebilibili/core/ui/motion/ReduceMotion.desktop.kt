package com.android.purebilibili.core.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sun.jna.Native
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import kotlin.time.TimeSource

internal object DesktopReduceMotionSupport {
    const val SPI_GETCLIENTAREAANIMATION: Int = 0x1042

    private interface User32Spi : StdCallLibrary {
        fun SystemParametersInfoW(
            uiAction: Int,
            uiParam: Int,
            pvParam: IntByReference,
            fWinIni: Int,
        ): Boolean
    }

    private val user32: User32Spi? by lazy {
        runCatching {
            Native.load("user32", User32Spi::class.java, W32APIOptions.UNICODE_OPTIONS)
        }.getOrNull()
    }

    /**
     * Queries Win32 `SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION)`.
     * Returns `true` if client-area animations are enabled, `false` if disabled,
     * or `null` when running off Windows or if the Win32 call fails.
     */
    fun queryClientAreaAnimationsEnabled(
        osName: String = System.getProperty("os.name", ""),
    ): Boolean? {
        if (!osName.contains("windows", ignoreCase = true)) return null
        val lib = user32 ?: return null
        val enabledFlag = IntByReference(1)
        val ok = runCatching {
            lib.SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION, 0, enabledFlag, 0)
        }.getOrDefault(false)
        return if (ok) enabledFlag.value != 0 else null
    }

    fun resolveReduceMotion(
        queryClientAreaAnimationEnabled: () -> Boolean?,
    ): Boolean = when (queryClientAreaAnimationEnabled()) {
        false -> true
        true, null -> false
    }

    fun readSystemReduceMotion(
        osName: String = System.getProperty("os.name", ""),
    ): Boolean = resolveReduceMotion { queryClientAreaAnimationsEnabled(osName) }
}

@Composable
actual fun rememberSystemReduceMotion(): Boolean =
    remember { DesktopReduceMotionSupport.readSystemReduceMotion() }

private val desktopMonotonicOrigin = TimeSource.Monotonic.markNow()

actual fun monotonicElapsedMs(): Long =
    desktopMonotonicOrigin.elapsedNow().inWholeMilliseconds
