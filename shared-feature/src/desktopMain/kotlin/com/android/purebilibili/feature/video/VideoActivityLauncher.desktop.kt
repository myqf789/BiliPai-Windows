package com.android.purebilibili.feature.video

import com.android.purebilibili.core.bridge.HomeEntryHooks
import com.android.purebilibili.core.platform.PlatformContext

actual object VideoActivityLauncher {
    actual fun openInAdjacentWindow(
        context: PlatformContext,
        bvid: String,
        cid: Long,
        title: String,
        coverUrl: String,
    ): Boolean {
        val trimmedBvid = bvid.trim()
        if (trimmedBvid.isEmpty()) return false
        val hook = HomeEntryHooks.onOpenVideoRequested ?: return false
        hook.invoke(trimmedBvid, cid)
        return true
    }
}
