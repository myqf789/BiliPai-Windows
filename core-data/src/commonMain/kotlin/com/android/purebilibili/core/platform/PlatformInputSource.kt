package com.android.purebilibili.core.platform

/**
 * Platform-independent input source for uploading binary assets without Android `Uri` coupling.
 */
interface PlatformInputSource {
    val fileName: String
    val mimeType: String
    val sizeBytes: Long?
    fun readBytes(): ByteArray?
}

class ByteArrayPlatformInputSource(
    override val fileName: String,
    override val mimeType: String,
    private val bytes: ByteArray,
) : PlatformInputSource {
    override val sizeBytes: Long = bytes.size.toLong()
    override fun readBytes(): ByteArray = bytes
}
