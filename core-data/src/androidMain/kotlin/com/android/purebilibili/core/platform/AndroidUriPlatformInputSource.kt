package com.android.purebilibili.core.platform

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream

class AndroidUriPlatformInputSource(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val fileName: String,
    override val mimeType: String,
) : StreamingPlatformInputSource {
    override val sizeBytes: Long?
        get() = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                    cursor.getLong(index)
                } else {
                    null
                }
            }
        }.getOrNull()

    override fun openStream(): InputStream? = resolver.openInputStream(uri)
}
