package com.android.purebilibili.desktop

data class Win10RuntimePolicy(
    val osName: String,
    val osVersion: String,
    val osArch: String,
    val isWindows: Boolean,
    val enableWin11MicaBackdrop: Boolean,
    val powerSavingSolidSurfaceDefault: Boolean,
    val skikoRenderApi: String,
)

object Win10Compatibility {
    fun resolveRuntimePolicy(
        osName: String = System.getProperty("os.name", ""),
        osVersion: String = System.getProperty("os.version", ""),
        osArch: String = System.getProperty("os.arch", ""),
    ): Win10RuntimePolicy {
        val isWindows = osName.contains("windows", ignoreCase = true)
        return Win10RuntimePolicy(
            osName = osName,
            osVersion = osVersion,
            osArch = osArch,
            isWindows = isWindows,
            // Explicitly forbid Win11-only Mica / DWMWA_SYSTEMBACKDROP_TYPE per AGENTS.md.
            enableWin11MicaBackdrop = false,
            powerSavingSolidSurfaceDefault = false,
            skikoRenderApi = System.getProperty("skiko.renderApi", if (isWindows) "DIRECT3D" else "AUTO"),
        )
    }
}
