package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext

expect object FileUtils {
    fun getPathFromUri(context: PlatformContext, uriString: String): String?
}
