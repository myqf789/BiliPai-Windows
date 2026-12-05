package com.android.purebilibili.feature.video.player

import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

const val EXTRA_MIUI_FOCUS_PARAM_MEDIA = "miui.focus.param.media"

private const val MAX_ISLAND_TITLE_LENGTH = 80
private const val MAX_ISLAND_CONTENT_LENGTH = 120

data class PlaybackSuperIslandShareData(
    val title: String,
    val content: String,
    val shareContent: String,
)

fun resolvePlaybackSuperIslandShareData(
    isLiveMode: Boolean,
    bvid: String?,
    roomId: Long,
    title: String,
    owner: String,
): PlaybackSuperIslandShareData? {
    val cleanOwner = owner.trim()
    val cleanTitle = title.trim()

    if (isLiveMode) {
        if (roomId <= 0L) return null
        val displayTitle = cleanTitle.ifBlank { "直播间 $roomId" }.take(MAX_ISLAND_TITLE_LENGTH)
        val displayContent = cleanOwner
            .ifBlank { "哔哩哔哩直播" }
            .take(MAX_ISLAND_CONTENT_LENGTH)
        return PlaybackSuperIslandShareData(
            title = displayTitle,
            content = displayContent,
            shareContent = "https://live.bilibili.com/$roomId",
        )
    }

    val cleanBvid = bvid?.trim().orEmpty()
    if (cleanBvid.isBlank()) return null

    val payload = buildVideoSharePayload(
        title = cleanTitle,
        bvid = cleanBvid,
        upName = cleanOwner,
    )
    val displayTitle = payload.title.take(MAX_ISLAND_TITLE_LENGTH)
    val displayContent = if (cleanOwner.isNotBlank()) {
        "UP主：$cleanOwner"
    } else {
        "哔哩哔哩视频"
    }.take(MAX_ISLAND_CONTENT_LENGTH)

    return PlaybackSuperIslandShareData(
        title = displayTitle,
        content = displayContent,
        shareContent = payload.url,
    )
}

fun resolveMediaMetadataSuperIslandShareData(
    bvidFromExtras: String?,
    mediaId: String?,
    metadataTitle: String?,
    metadataArtist: String?,
    fallbackBvid: String? = null,
    fallbackTitle: String = "",
    fallbackOwner: String = "",
): PlaybackSuperIslandShareData? {
    val bvidFromMediaId = mediaId
        ?.substringBefore(':')
        ?.trim()
        ?.takeIf { it.startsWith("BV", ignoreCase = true) }
    val bvid = bvidFromExtras
        ?.takeIf { it.isNotBlank() }
        ?: bvidFromMediaId
        ?: fallbackBvid
    val title = metadataTitle
        ?.takeIf { it.isNotBlank() }
        ?: fallbackTitle
    val owner = metadataArtist
        ?.takeIf { it.isNotBlank() }
        ?: fallbackOwner
    return resolvePlaybackSuperIslandShareData(
        isLiveMode = false,
        bvid = bvid,
        roomId = 0L,
        title = title,
        owner = owner,
    )
}

/**
 * 构建小米 HyperOS 媒体通知超级岛拖拽分享参数（miui.focus.param.media）。
 * 媒体通知封面由系统自动读取 MediaStyle/LargeIcon，不额外重复传递 pic URL。
 */
fun buildMiuiFocusMediaIslandParamJson(shareData: PlaybackSuperIslandShareData): String {
    val root = buildJsonObject {
        putJsonObject("param_v2") {
            putJsonObject("param_island") {
                putJsonObject("shareData") {
                    put("title", shareData.title)
                    put("content", shareData.content)
                    put("shareContent", shareData.shareContent)
                }
            }
        }
    }
    return root.toString()
}
