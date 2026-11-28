package com.android.purebilibili.core.platform

import java.io.File
import java.io.InputStream

interface StreamingPlatformInputSource : PlatformInputSource {
    fun openStream(): InputStream?

    override fun readBytes(): ByteArray? = openStream()?.use { it.readBytes() }
}

class FilePlatformInputSource(
    private val file: File,
    override val fileName: String = file.name.ifBlank { "upload.bin" },
    override val mimeType: String = "application/octet-stream",
) : StreamingPlatformInputSource {
    override val sizeBytes: Long?
        get() = if (file.isFile) file.length() else null

    override fun openStream(): InputStream? = if (file.isFile) file.inputStream() else null
}
