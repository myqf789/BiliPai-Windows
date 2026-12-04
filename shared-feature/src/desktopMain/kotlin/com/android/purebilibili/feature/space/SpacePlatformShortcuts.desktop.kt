package com.android.purebilibili.feature.space

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge

internal actual fun canPinSpaceShortcuts(context: PlatformContext): Boolean = true

internal actual fun pinSpaceShortcut(context: PlatformContext, mid: Long, name: String): Boolean {
    return PlatformShareBridge.copyToClipboard(
        context = context,
        label = name.ifBlank { "UP主空间" },
        text = "https://space.bilibili.com/$mid",
    )
}
