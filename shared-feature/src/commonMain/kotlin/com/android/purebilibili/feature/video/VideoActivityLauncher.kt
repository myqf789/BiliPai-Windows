package com.android.purebilibili.feature.video

import com.android.purebilibili.core.platform.PlatformContext

expect object VideoActivityLauncher {
    fun openInAdjacentWindow(
        context: PlatformContext,
        bvid: String,
        cid: Long = 0L,
        title: String = "",
        coverUrl: String = "",
    ): Boolean
}
