package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.data.model.response.ReplyItem

private val REPLY_BANGUMI_EP_REGEX = Regex("/bangumi/play/ep(\\d+)")
private val REPLY_PAGE_PARAM_REGEX = Regex("[?&]p=\\d+")
internal val REPLY_PREFIX_PATTERN = Regex("^回复 (@.+?)(\\s*[:：])")

internal expect fun urlEncodeReplyUriParam(value: String): String

internal fun resolveReplyCommentShareUrl(
    item: ReplyItem,
    context: com.android.purebilibili.feature.share.ReplyShareContext? = null,
): String {
    val rootId = if (item.root > 0L) item.root else item.rpid
    val episodeId = context?.url?.let { REPLY_BANGUMI_EP_REGEX.find(it)?.groupValues?.get(1) }
    if (item.replyType != 1 || episodeId != null) {
        val enterUri = if (episodeId != null) "bilibili://pgc/season/ep/$episodeId" else
            context?.url?.takeIf { it.isNotBlank() } ?: when (item.replyType) {
                11, 17 -> "bilibili://following/detail/${item.oid}"
                12 -> "https://www.bilibili.com/read/cv${item.oid}"
                14 -> "https://www.bilibili.com/audio/au${item.oid}"
                27 -> "https://www.bilibili.com/h5/match/data/detail/${item.oid}"
                else -> ""
            }
        return buildString {
            append("bilibili://comment/detail/${item.replyType}/${item.oid}/$rootId/?")
            if (item.root > 0L && item.rpid > 0L) append("anchor=${item.rpid}&")
            append("enterUri=")
            append(urlEncodeReplyUriParam(enterUri))
        }
    }
    val base = context?.url?.takeIf { it.contains("/video/") }
        ?: "https://www.bilibili.com/video/av${item.oid}"
    return buildString {
        append(base)
        append(if ('?' in base) '&' else '?')
        append("comment_on=1&comment_root_id=$rootId")
        if (item.root > 0L && item.rpid > 0L) append("&comment_secondary_id=${item.rpid}")
        if (context != null && context.page > 1 && !REPLY_PAGE_PARAM_REGEX.containsMatchIn(base)) append("&p=${context.page}")
    }
}

internal fun buildReplyCommentShareText(
    item: ReplyItem,
    context: com.android.purebilibili.feature.share.ReplyShareContext? = null,
): String {
    return buildString {
        append(item.member.uname.ifBlank { "未知用户" })
        append(": ")
        append(item.content.message.trim())
        val url = resolveReplyCommentShareUrl(item, context)
        if (url.isNotBlank()) {
            append('\n')
            append(url)
        }
    }
}
