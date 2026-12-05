package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.store.SettingsManager
import java.io.File
import java.io.InputStream

internal actual fun saveBytesToCustomImageSaveDirectory(
    context: PlatformContext,
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
): Boolean = bytes.inputStream().use { stream ->
    saveStreamToCustomImageSaveDirectory(
        context = context,
        stream = stream,
        fileName = fileName,
        mimeType = mimeType,
    )
}

internal fun saveStreamToCustomImageSaveDirectory(
    context: PlatformContext,
    stream: InputStream,
    fileName: String,
    mimeType: String,
): Boolean {
    val rawDir = SettingsManager.getImageSaveTreeUriSync(context)?.trim().orEmpty()
    if (rawDir.isBlank()) return false
    val directory = when {
        rawDir.startsWith("file://") -> runCatching { File(java.net.URI(rawDir)) }.getOrNull()
        rawDir.startsWith("content://") -> null
        else -> File(rawDir)
    } ?: return false
    if (!directory.isDirectory && !directory.mkdirs()) return false
    if (!directory.canWrite()) return false
    return runCatching {
        val safeName = fileName.ifBlank { "BiliPai_${currentEpochMillis()}" }
        val target = File(directory, safeName)
        target.outputStream().use { output ->
            stream.copyTo(output, 64 * 1024)
        }
        true
    }.getOrDefault(false)
}
