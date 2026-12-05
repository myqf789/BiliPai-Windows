package com.android.purebilibili.feature.plugin

import java.awt.Window

internal actual fun isEyeProtectionAppInForeground(): Boolean {
    val windows = Window.getWindows()
    return windows.isEmpty() || windows.any { it.isVisible }
}
