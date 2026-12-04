package com.android.purebilibili.feature.live

import androidx.compose.runtime.Immutable
import com.android.purebilibili.data.model.response.LiveMessageEmote
import com.android.purebilibili.data.model.response.LiveMessageMedal
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 直播弹幕 UI 模型 */
@Immutable
@Serializable
data class LiveDanmakuItem(
    val text: String,
    val color: Int = 16777215,
    val mode: Int = 1,
    val uid: Long = 0,
    val uname: String = "",
    val isSelf: Boolean = false,
    val emoticon: LiveMessageEmote? = null,
    val inlineEmotes: Map<String, LiveMessageEmote> = emptyMap(),
    val emoticonUrl: String? = null,
    val medal: LiveMessageMedal? = null,
    val rawMessage: JsonObject? = null,
    val medalName: String = "",
    val medalLevel: Int = 0,
    val medalColor: Int = 0,
    val userLevel: Int = 0,
    val isAdmin: Boolean = false,
    val guardLevel: Int = 0,
    val replyToName: String = "",
    val replyToUid: Long = 0L,
    val isSuperChat: Boolean = false,
    val superChatId: Long = 0,
    val superChatPrice: String = "",
    val superChatBackgroundColor: Int = 0,
    val superChatHeaderColor: Int = 0,
    val superChatMessageColor: Int = 0,
    val superChatNameColor: Int = 0,
    val superChatFace: String = "",
    val superChatFaceFrame: String = "",
    val superChatHeaderImage: String = "",
    val superChatRawInfo: String = "",
    val dmType: Int = 0,
    val idStr: String = "",
    val reportTs: Long = 0,
    val reportSign: String = "",
    val superChatToken: String = "",
    val superChatReportTs: Long = 0,
    val superChatDuration: Int = 0,
    val superChatStartTime: Long = 0,
    val superChatEndTime: Long = 0,
    val isSystem: Boolean = false,
    val originRoomId: Long = 0L,
)

@Immutable
data class LiveChatMessage(
    val sequence: Long,
    val item: LiveDanmakuItem,
)

/** 主播信息 */
@Immutable
data class AnchorInfo(
    val uid: Long = 0,
    val uname: String = "",
    val face: String = "",
    val followers: Long = 0,
    val officialTitle: String = "",
)

/** 直播间信息 */
@Immutable
data class RoomInfo(
    val roomId: Long = 0,
    val title: String = "",
    val cover: String = "",
    val areaName: String = "",
    val parentAreaName: String = "",
    val online: Int = 0,
    val liveStatus: Int = 0,
    val liveStartTime: Long = 0,
    val isPortrait: Boolean = false,
    val background: String = "",
    val appBackground: String = "",
    val watchedText: String = "",
    val onlineRankText: String = "",
    val description: String = "",
    val tags: String = "",
)
