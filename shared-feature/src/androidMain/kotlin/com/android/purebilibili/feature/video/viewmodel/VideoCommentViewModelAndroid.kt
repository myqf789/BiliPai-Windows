package com.android.purebilibili.feature.video.viewmodel

import android.net.Uri
import kotlin.jvm.JvmName

@JvmName("sendCommentUris")
fun VideoCommentViewModel.sendComment(
    message: String,
    imageUris: List<Uri>,
    syncToDynamic: Boolean = false,
) = sendComment(
    message = message,
    imageUris = imageUris.map(Uri::toString),
    syncToDynamic = syncToDynamic,
)

@JvmName("updateCommentDraftUris")
fun VideoCommentViewModel.updateCommentDraft(
    sessionId: Long,
    replyRpid: Long?,
    text: String,
    imageUris: List<Uri>,
    syncToDynamic: Boolean,
) = updateCommentDraft(
    sessionId = sessionId,
    replyRpid = replyRpid,
    text = text,
    imageUris = imageUris.map(Uri::toString),
    syncToDynamic = syncToDynamic,
)
