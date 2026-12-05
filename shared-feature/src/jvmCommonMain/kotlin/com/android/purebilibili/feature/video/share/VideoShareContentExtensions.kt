package com.android.purebilibili.feature.video.share

internal fun VideoSharePayload.asContentSharePayload() = com.android.purebilibili.feature.share.ContentSharePayload(
    key = "video:$bvid:$page", title = title, url = url, cover = coverUrl,
    author = upName, authorId = authorId, bvid = bvid, dynamicType = 8, positionMs = positionMs,
)

internal fun VideoSharePayload.withPosition(enabled: Boolean): VideoSharePayload {
    if (!enabled || positionMs <= 0) return this
    val preciseUrl = com.android.purebilibili.feature.share.buildPositionShareUrl(url, positionMs)
    return copy(url = preciseUrl, text = "【$title】\n$preciseUrl")
}
