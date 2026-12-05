package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext

internal actual fun persistImageSaveTreePermission(
    context: PlatformContext,
    treeUriOrPath: String,
) = Unit

internal actual fun updatePlatformDiagnosticsEnabled(
    context: PlatformContext,
    enabled: Boolean,
) = Unit

internal actual fun openAppOpenByDefaultSettings(context: PlatformContext): Boolean = runCatching {
    val osName = System.getProperty("os.name").orEmpty()
    if (osName.contains("Windows", ignoreCase = true)) {
        ProcessBuilder("cmd", "/c", "start", "ms-settings:defaultapps").start()
        true
    } else {
        false
    }
}.getOrDefault(false)
