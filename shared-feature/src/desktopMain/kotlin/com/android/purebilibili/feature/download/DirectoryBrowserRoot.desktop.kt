package com.android.purebilibili.feature.download

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

internal actual fun defaultDirectoryBrowserRoot(context: PlatformContext): String? =
    AppPaths.downloadsDir(context).takeIf { File(it).exists() }
        ?: System.getProperty("user.home")?.takeIf { File(it).exists() }
