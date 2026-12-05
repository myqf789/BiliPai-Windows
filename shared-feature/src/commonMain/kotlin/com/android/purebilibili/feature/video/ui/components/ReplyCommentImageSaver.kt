package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.data.model.response.ReplyItem

internal data class ReplyCommentImageSpec(
    val authorName: String,
    val message: String,
    val metadataText: String,
    val qrUrl: String,
    val footerText: String,
    val generatedAtText: String
)

internal expect fun formatReplyCommentPreciseTime(timestampSeconds: Long): String

internal expect fun formatReplyCommentGeneratedAt(generatedAtMillis: Long): String

internal fun buildReplyCommentImageSpec(
    item: ReplyItem,
    generatedAtMillis: Long = currentEpochMillis()
): ReplyCommentImageSpec {
    val url = resolveReplyCommentShareUrl(item)
    val likeText = item.like.takeIf { it > 0 }?.let { "${it}赞" }
    // 保存的评论图片始终保留完整发布时间（含秒），不受“详细评论时间显示”偏好影响
    val metadata = listOfNotNull(
        formatReplyCommentPreciseTime(item.ctime).takeIf { it.isNotBlank() },
        likeText
    ).joinToString(" · ")
    val generatedAt = formatReplyCommentGeneratedAt(generatedAtMillis)
    return ReplyCommentImageSpec(
        authorName = item.member.uname.ifBlank { "未知用户" },
        message = item.content.message.trim().ifBlank { "（空评论）" },
        metadataText = metadata,
        qrUrl = url,
        footerText = "识别二维码，查看评论",
        generatedAtText = generatedAt
    )
}
