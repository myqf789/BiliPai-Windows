package com.android.purebilibili.feature.home.components.cards

import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import java.net.URI

internal actual suspend fun resolveWallpaperFileRevision(
    context: PlatformContext,
    uri: String,
): String {
    val file = when {
        uri.startsWith("file://") -> runCatching { File(URI(uri)) }.getOrNull()
        uri.startsWith("/") || (uri.length >= 3 && uri[1] == ':') -> File(uri)
        else -> null
    } ?: return ""
    return if (file.exists()) "${file.lastModified()}_${file.length()}" else ""
}
