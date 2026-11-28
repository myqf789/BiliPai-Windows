package com.android.purebilibili.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.android.purebilibili.core.platform.AndroidUriPlatformInputSource
import com.android.purebilibili.core.platform.PlatformContext

suspend fun DynamicCreateRepository.uploadVoteImage(context: Context, uri: Uri): Result<String> {
    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
    }.getOrNull() ?: "vote.jpg"
    return uploadVoteImage(
        context = context,
        source = AndroidUriPlatformInputSource(
            resolver = context.contentResolver,
            uri = uri,
            fileName = displayName,
            mimeType = mime,
        ),
    )
}
