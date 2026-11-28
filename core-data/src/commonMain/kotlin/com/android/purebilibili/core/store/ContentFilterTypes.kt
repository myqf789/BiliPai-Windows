package com.android.purebilibili.core.store

enum class ContentFilterReason {
    BLOCKED_USER, KEYWORD, TITLE_PATTERN, AD_TITLE, GOODS, GOODS_DYNAMIC, AI_BOT, REPEATED_REPLY,
    DURATION, PLAY_COUNT, LIKE_RATIO, CATEGORY, SPONSORED, CLICKBAIT, TAG, PLUGIN,
    DYNAMIC_FORWARD, DYNAMIC_LOTTERY, DYNAMIC_RESERVE, DYNAMIC_ARTICLE, DYNAMIC_LIVE,
}

enum class FilteredContentKind { COMMENT, VIDEO, DYNAMIC }

data class ContentFilterHit(
    val id: String,
    val text: String,
    val author: String,
    val reason: ContentFilterReason,
    val pluginName: String = "",
    val authorMid: Long = 0L,
    val matchedRule: String = "",
)

const val CONTENT_FILTER_HISTORY_LIMIT = 100
