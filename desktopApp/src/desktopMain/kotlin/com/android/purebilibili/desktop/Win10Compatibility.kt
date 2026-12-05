package com.android.purebilibili.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg

data class Win10BuildInfo(
    val osName: String,
    val osVersion: String,
    val majorVersion: Int,
    val minorVersion: Int,
    val buildNumber: Int,
    val isWindows: Boolean,
    val isWin10_1903OrNewer: Boolean,
    val isWin10_20H1OrNewer: Boolean,
    val isWin10_22H2OrNewer: Boolean,
    val isWin11OrNewer: Boolean,
)

data class Win10RuntimePolicy(
    val osName: String,
    val osVersion: String,
    val osArch: String,
    val isWindows: Boolean,
    val buildInfo: Win10BuildInfo,
    val darkTitleBarDwmAttribute: Int?,
    val enableWin11MicaBackdrop: Boolean,
    val powerSavingSolidSurfaceDefault: Boolean,
    val skikoRenderApi: String,
)

object Win10Compatibility {
    /** Win10 1903-1909 (Build 18362..18984) dark titlebar DWM attribute. */
    const val DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1: Int = 19

    /** Win10 2004 / 20H1+ (Build >= 19041) dark titlebar DWM attribute. */
    const val DWMWA_USE_IMMERSIVE_DARK_MODE: Int = 20

    /** Strictly banned Win11-only backdrop attributes per AGENTS.md. */
    const val DWMWA_SYSTEMBACKDROP_TYPE: Int = 38
    const val DWMWA_MICA_EFFECT: Int = 1029

    const val WIN10_1903_BUILD = 18362
    const val WIN10_20H1_BUILD = 19041
    const val WIN10_22H2_BUILD = 19045
    const val WIN11_21H2_BUILD = 22000

    val FORBIDDEN_WIN11_DWM_ATTRIBUTES: Set<Int> = setOf(
        DWMWA_SYSTEMBACKDROP_TYPE,
        DWMWA_MICA_EFFECT,
    )

    fun isForbiddenWin11DwmAttribute(attribute: Int): Boolean =
        attribute in FORBIDDEN_WIN11_DWM_ATTRIBUTES

    fun resolveDarkModeDwmAttribute(buildInfo: Win10BuildInfo): Int? {
        if (!buildInfo.isWindows) return null
        return when {
            buildInfo.buildNumber >= WIN10_20H1_BUILD -> DWMWA_USE_IMMERSIVE_DARK_MODE
            buildInfo.buildNumber >= WIN10_1903_BUILD -> DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1
            else -> null
        }
    }

    fun parseBuildInfo(
        osName: String = System.getProperty("os.name", ""),
        osVersion: String = System.getProperty("os.version", ""),
        registryBuildNumber: String? = null,
    ): Win10BuildInfo {
        val isWindows = osName.contains("windows", ignoreCase = true)
        val versionParts = osVersion.split('.').mapNotNull { it.trim().toIntOrNull() }
        val major = versionParts.getOrElse(0) { 0 }
        val minor = versionParts.getOrElse(1) { 0 }
        val osVersionBuild = versionParts.getOrNull(2) ?: 0
        val parsedRegistryBuild = registryBuildNumber?.trim()?.toIntOrNull() ?: 0
        val effectiveBuild = maxOf(parsedRegistryBuild, osVersionBuild)
        val isWin11 = isWindows && (osName.contains("11") || effectiveBuild >= WIN11_21H2_BUILD)
        return Win10BuildInfo(
            osName = osName,
            osVersion = osVersion,
            majorVersion = major,
            minorVersion = minor,
            buildNumber = effectiveBuild,
            isWindows = isWindows,
            isWin10_1903OrNewer = isWindows && effectiveBuild >= WIN10_1903_BUILD,
            isWin10_20H1OrNewer = isWindows && effectiveBuild >= WIN10_20H1_BUILD,
            isWin10_22H2OrNewer = isWindows && effectiveBuild >= WIN10_22H2_BUILD,
            isWin11OrNewer = isWin11,
        )
    }

    fun probeWindowsBuildInfo(
        osName: String = System.getProperty("os.name", ""),
        osVersion: String = System.getProperty("os.version", ""),
    ): Win10BuildInfo {
        val isWindows = osName.contains("windows", ignoreCase = true)
        val regBuild = if (isWindows) {
            runCatching {
                Advapi32Util.registryGetStringValue(
                    WinReg.HKEY_LOCAL_MACHINE,
                    "SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion",
                    "CurrentBuildNumber",
                )
            }.getOrNull()
                ?: runCatching {
                    Advapi32Util.registryGetStringValue(
                        WinReg.HKEY_LOCAL_MACHINE,
                        "SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion",
                        "CurrentBuild",
                    )
                }.getOrNull()
        } else {
            null
        }
        return parseBuildInfo(
            osName = osName,
            osVersion = osVersion,
            registryBuildNumber = regBuild,
        )
    }

    fun probeWindowsAppsUseLightTheme(
        osName: String = System.getProperty("os.name", ""),
    ): Boolean {
        if (!osName.contains("windows", ignoreCase = true)) return true
        return runCatching {
            val value = Advapi32Util.registryGetIntValue(
                WinReg.HKEY_CURRENT_USER,
                "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                "AppsUseLightTheme",
            )
            value != 0
        }.getOrDefault(true)
    }

    fun resolveRuntimePolicy(
        osName: String = System.getProperty("os.name", ""),
        osVersion: String = System.getProperty("os.version", ""),
        osArch: String = System.getProperty("os.arch", ""),
        registryBuildNumber: String? = null,
    ): Win10RuntimePolicy {
        val buildInfo = if (registryBuildNumber != null) {
            parseBuildInfo(osName = osName, osVersion = osVersion, registryBuildNumber = registryBuildNumber)
        } else {
            probeWindowsBuildInfo(osName = osName, osVersion = osVersion)
        }
        return Win10RuntimePolicy(
            osName = osName,
            osVersion = osVersion,
            osArch = osArch,
            isWindows = buildInfo.isWindows,
            buildInfo = buildInfo,
            darkTitleBarDwmAttribute = resolveDarkModeDwmAttribute(buildInfo),
            // Explicitly forbid Win11-only Mica / DWMWA_SYSTEMBACKDROP_TYPE per AGENTS.md.
            enableWin11MicaBackdrop = false,
            powerSavingSolidSurfaceDefault = false,
            skikoRenderApi = System.getProperty("skiko.renderApi", if (buildInfo.isWindows) "OPENGL" else "AUTO"),
        )
    }
}
