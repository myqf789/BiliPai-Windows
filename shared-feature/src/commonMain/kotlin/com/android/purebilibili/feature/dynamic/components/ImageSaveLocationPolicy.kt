package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.platform.PlatformContext

internal enum class ImageSaveDestination {
    MEDIA_STORE,
    SAF_TREE,
}

internal fun shouldUseImageSaveTreeUri(uri: String?): Boolean =
    !uri.isNullOrBlank() && uri.trim().startsWith("content://")

internal fun resolveImageSaveDestination(uri: String?): ImageSaveDestination {
    return if (shouldUseImageSaveTreeUri(uri)) {
        ImageSaveDestination.SAF_TREE
    } else {
        ImageSaveDestination.MEDIA_STORE
    }
}

internal fun resolveDefaultImageMediaStoreRelativePath(): String = "Pictures/BiliPai"

internal expect fun saveBytesToCustomImageSaveDirectory(
    context: PlatformContext,
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
): Boolean
