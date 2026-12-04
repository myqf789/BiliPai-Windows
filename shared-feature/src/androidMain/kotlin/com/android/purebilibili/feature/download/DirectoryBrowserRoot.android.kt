package com.android.purebilibili.feature.download

import android.os.Environment
import com.android.purebilibili.core.platform.PlatformContext

@Suppress("DEPRECATION")
internal actual fun defaultDirectoryBrowserRoot(context: PlatformContext): String? =
    Environment.getExternalStorageDirectory()?.takeIf { it.exists() }?.absolutePath
