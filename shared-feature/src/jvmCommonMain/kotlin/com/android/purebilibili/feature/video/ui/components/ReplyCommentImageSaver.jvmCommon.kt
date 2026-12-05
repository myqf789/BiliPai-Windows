package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.ReplyItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal actual fun formatReplyCommentPreciseTime(timestampSeconds: Long): String =
    FormatUtils.formatPrecisePublishTime(
        timestampSeconds = timestampSeconds,
        pattern = "yyyy-MM-dd HH:mm:ss"
    )

internal actual fun formatReplyCommentGeneratedAt(generatedAtMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(generatedAtMillis))

suspend fun saveReplyCommentImageToGallery(context: PlatformContext, item: ReplyItem): Boolean =
    withContext(Dispatchers.IO) {
        try {
            com.android.purebilibili.feature.share.saveShareImageDocument(
                context,
                com.android.purebilibili.feature.share.replyShareDocument(item)
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }
