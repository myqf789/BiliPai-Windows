package com.android.purebilibili.feature.video.share

const val WECHAT_PACKAGE_NAME = "com.tencent.mm"
const val QQ_PACKAGE_NAME = "com.tencent.mobileqq"

data class VideoSharePayload(
    val title: String,
    val bvid: String,
    val coverUrl: String,
    val url: String,
    val text: String,
    val upName: String = "",
    val playCountText: String = "",
    val page: Int = 1,
    val positionMs: Long = 0,
    val authorId: Long = 0,
)

enum class VideoShareTarget(val packageName: String?) {
    BILIBILI_FRIENDS(null),
    BILIBILI_DYNAMIC(null),
    WECHAT(WECHAT_PACKAGE_NAME),
    QQ(QQ_PACKAGE_NAME),
    COPY_LINK(null),
    MORE(null)
}

fun resolveVideoShareRecipientIds(
    selectedIds: Set<Long>,
    followings: List<com.android.purebilibili.data.model.response.FollowingUser>,
    selfMid: Long,
): List<Long> = followings.asSequence()
    .map { it.mid }
    .filter { it > 0L && it != selfMid && it in selectedIds }
    .distinct()
    .toList()

enum class VideoShareStyle {
    LINK,
    CARD,
}

fun buildVideoSharePayload(
    title: String,
    bvid: String,
    coverUrl: String = "",
    upName: String = "",
    playCountText: String = "",
    page: Int = 1,
    positionMs: Long = 0,
    authorId: Long = 0,
): VideoSharePayload {
    val cleanTitle = title.trim()
    val cleanBvid = bvid.trim()
    val fallbackTitle = cleanTitle.ifBlank { cleanBvid }
    val url = "https://www.bilibili.com/video/$cleanBvid" + if (page > 1) "?p=$page" else ""
    return VideoSharePayload(
        title = fallbackTitle,
        bvid = cleanBvid,
        coverUrl = coverUrl.trim(),
        url = url,
        text = "【$fallbackTitle】\n$url",
        upName = upName.trim(),
        playCountText = playCountText.trim(),
        page = page.coerceAtLeast(1),
        positionMs = positionMs.coerceAtLeast(0),
        authorId = authorId,
    )
}

fun resolveVideoShareCardMetaLine(payload: VideoSharePayload): String {
    val parts = buildList {
        if (payload.upName.isNotBlank()) {
            add("UP主：${payload.upName}")
        }
        if (payload.playCountText.isNotBlank()) {
            add("播放：${payload.playCountText}")
        }
    }
    return parts.joinToString("  ·  ")
}

/**
 * 宿主 App 常把 Display Name / 文件名当消息标题，因此用净化后的视频标题命名。
 */
fun resolveVideoShareCardFileName(payload: VideoSharePayload): String {
    val rawTitle = payload.title.ifBlank { payload.bvid }.ifBlank { "video" }
    val sanitized = rawTitle
        .map { ch ->
            if (ch.isLetterOrDigit() || ch in "._- 《》【】（）()、，。！？") ch else '_'
        }
        .joinToString("")
        .trim()
        .replace(Regex("\\s+"), "_")
        .take(40)
        .trim('_')
        .ifBlank { payload.bvid.ifBlank { "video" } }
    return "BiliPai_share_card_$sanitized.jpg"
}

fun resolveVideoShareChooserTitle(payload: VideoSharePayload): String {
    return "分享「${payload.title}」"
}

/**
 * 同一分享包下可响应 ACTION_SEND 的 Activity 候选。
 */
data class ShareActivityCandidate(
    val packageName: String,
    val className: String,
    val label: String,
)

private val SHARE_EXCLUDE_LABEL_TOKENS = listOf(
    "收藏",
    "电脑",
    "闪传",
    "传输",
    "空间",
    "朋友圈",
    "时间线",
    "卡包",
    "表情",
    "钱包",
    "Favorite",
    "Timeline",
    "TimeLine",
    "Flash",
    "Wallet",
)

private val SHARE_EXCLUDE_CLASS_TOKENS = listOf(
    "AddFavorite",
    "Favorite",
    "Fav",
    "Timeline",
    "TimeLine",
    "FlashTransfer",
    "QfileJump",
    "MyComputer",
    "Wallet",
    "QZone",
    "Qzone",
)

private val SHARE_FRIEND_LABEL_TOKENS = listOf(
    "发送给",
    "发给",
    "朋友",
    "好友",
    "聊天",
    "SendTo",
    "Send to",
    "Friend",
    "Chat",
)

private val SHARE_FRIEND_CLASS_TOKENS = listOf(
    "SendToFriend",
    "ShareToFriend",
    "ShareImgUI",
    "SendToFriendUI",
    "JumpActivity",
    "ShareUI",
)

private fun containsAnyToken(value: String, tokens: List<String>): Boolean {
    return tokens.any { token -> value.contains(token, ignoreCase = true) }
}

/**
 * 排除收藏 / 闪传 / 我的电脑等非「发给好友」入口，避免系统 Resolver 二次选择。
 */
fun isExcludedShareActivity(candidate: ShareActivityCandidate): Boolean {
    return containsAnyToken(candidate.label, SHARE_EXCLUDE_LABEL_TOKENS) ||
        containsAnyToken(candidate.className, SHARE_EXCLUDE_CLASS_TOKENS)
}

/**
 * 为分享入口打分：好友聊天入口优先；被排除的入口返回 0。
 */
fun scoreShareActivityCandidate(candidate: ShareActivityCandidate): Int {
    if (isExcludedShareActivity(candidate)) return 0
    var score = 1
    if (containsAnyToken(candidate.label, SHARE_FRIEND_LABEL_TOKENS)) {
        score += 12
    }
    val simpleName = candidate.className.substringAfterLast('.')
    if (containsAnyToken(candidate.className, SHARE_FRIEND_CLASS_TOKENS) ||
        containsAnyToken(simpleName, SHARE_FRIEND_CLASS_TOKENS)
    ) {
        score += 10
    }
    if (simpleName.length <= 20) {
        score += 1
    }
    return score
}

/**
 * 从候选中选出最接近「发送给好友 / 选一个聊天」的 Activity；全部不达标时返回 null，回退包级分享。
 */
fun resolvePreferredShareActivity(
    candidates: List<ShareActivityCandidate>,
): ShareActivityCandidate? {
    return candidates
        .mapNotNull { candidate ->
            val score = scoreShareActivityCandidate(candidate)
            if (score <= 0) null else candidate to score
        }
        .maxByOrNull { it.second }
        ?.first
}
