package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import java.net.URI

actual object FileUtils {
    actual fun getPathFromUri(context: PlatformContext, uriString: String): String? =
        runCatching {
            val trimmed = uriString.trim()
            if (trimmed.startsWith("file:", ignoreCase = true)) {
                File(URI(trimmed)).absolutePath
            } else {
                trimmed.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
}
