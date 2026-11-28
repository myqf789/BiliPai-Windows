package com.android.purebilibili.core.platform

import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap

actual object PlatformUriInputResolver {
    actual fun resolve(
        context: PlatformContext,
        uriString: String,
        defaultFileName: String,
    ): PlatformInputSource? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?: uri.path?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }?.let {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.lowercase())
            }
            ?: "image/jpeg"
        val fileName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
        }.getOrNull() ?: defaultFileName
        return AndroidUriPlatformInputSource(
            resolver = context.contentResolver,
            uri = uri,
            fileName = fileName,
            mimeType = mimeType,
        )
    }
}
