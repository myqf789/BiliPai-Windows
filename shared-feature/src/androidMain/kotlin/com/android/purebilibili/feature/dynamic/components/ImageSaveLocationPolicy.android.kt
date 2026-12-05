package com.android.purebilibili.feature.dynamic.components

import android.net.Uri
import android.provider.DocumentsContract
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.SettingsManager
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
    val rawTreeUri = SettingsManager.getImageSaveTreeUriSync(context)
    if (resolveImageSaveDestination(rawTreeUri) != ImageSaveDestination.SAF_TREE) {
        return false
    }
    val treeUri = Uri.parse(rawTreeUri)
    return runCatching {
        if (!DocumentsContract.isTreeUri(treeUri)) return false
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
        val targetUri = DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            mimeType,
            fileName,
        ) ?: return false
        context.contentResolver.openOutputStream(targetUri)?.use { output ->
            stream.copyTo(output, 64 * 1024)
        } ?: return false
        true
    }.getOrDefault(false)
}
