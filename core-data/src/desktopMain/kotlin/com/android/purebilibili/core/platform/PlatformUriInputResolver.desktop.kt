package com.android.purebilibili.core.platform

import java.io.File
import java.net.URI
import java.nio.file.Files

actual object PlatformUriInputResolver {
    actual fun resolve(
        context: PlatformContext,
        uriString: String,
        defaultFileName: String,
    ): PlatformInputSource? {
        val file = runCatching {
            if (uriString.startsWith("file:", ignoreCase = true)) {
                File(URI(uriString))
            } else {
                File(uriString)
            }
        }.getOrNull()?.takeIf { it.isFile } ?: return null
        val mimeType = runCatching { Files.probeContentType(file.toPath()) }.getOrNull()
            ?: "image/jpeg"
        return FilePlatformInputSource(
            file = file,
            fileName = file.name.ifBlank { defaultFileName },
            mimeType = mimeType,
        )
    }
}
