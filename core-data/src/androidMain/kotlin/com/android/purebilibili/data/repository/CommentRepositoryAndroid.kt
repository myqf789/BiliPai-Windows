package com.android.purebilibili.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.android.purebilibili.core.platform.AndroidUriPlatformInputSource
import com.android.purebilibili.data.model.response.ReplyPicture

/** Android compatibility shim preserving the ContentResolver/Uri uploadCommentImage signature. */
suspend fun CommentRepository.uploadCommentImage(
    fileName: String,
    mimeType: String,
    resolver: ContentResolver,
    uri: Uri,
    biz: String = "new_dyn",
): Result<ReplyPicture> = uploadCommentImage(
    source = AndroidUriPlatformInputSource(
        resolver = resolver,
        uri = uri,
        fileName = fileName,
        mimeType = mimeType,
    ),
    biz = biz,
)
