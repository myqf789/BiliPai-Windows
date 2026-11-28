package com.android.purebilibili.core.util

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

actual object FileUtils {
    actual fun getPathFromUri(context: PlatformContext, uriString: String): String? =
        getPathFromUri(context, Uri.parse(uriString))

    fun getPathFromUri(context: Context, uri: Uri): String? {
        try {
            if (DocumentsContract.isTreeUri(uri)) {
                val docId = DocumentsContract.getTreeDocumentId(uri)
                val split = docId.split(":")
                if (split.size >= 2) {
                    val type = split[0]
                    val path = split[1]

                    if ("primary".equals(type, ignoreCase = true)) {
                        return Environment.getExternalStorageDirectory().toString() + "/" + path
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as android.os.storage.StorageManager
                        val storageVolume = storageManager.storageVolumes.find { it.uuid == type }
                        if (storageVolume != null) {
                            val directory = storageVolume.directory
                            if (directory != null) {
                                return File(directory, path).absolutePath
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Logger.e("FileUtils", "Failed to parse URI: $uri", e)
        }
        return null
    }
}
