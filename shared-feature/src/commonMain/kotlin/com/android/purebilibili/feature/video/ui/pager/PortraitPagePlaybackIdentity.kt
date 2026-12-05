package com.android.purebilibili.feature.video.ui.pager

import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.ViewInfo

internal data class PortraitPagePlaybackIdentity(
    val bvid: String,
    val aid: Long,
    val cid: Long
)

internal fun resolvePortraitPagePlaybackIdentity(item: Any): PortraitPagePlaybackIdentity? {
    return when (item) {
        is ViewInfo -> {
            val bvid = item.bvid.trim()
            if (bvid.isEmpty()) null
            else PortraitPagePlaybackIdentity(
                bvid = bvid,
                aid = item.aid,
                cid = item.cid
            )
        }

        is RelatedVideo -> {
            val bvid = item.bvid.trim()
            if (bvid.isEmpty()) null
            else PortraitPagePlaybackIdentity(
                bvid = bvid,
                aid = item.aid,
                cid = item.cid
            )
        }

        else -> null
    }
}

internal fun toViewInfoForPortraitDetail(related: RelatedVideo): ViewInfo {
    return ViewInfo(
        bvid = related.bvid,
        aid = related.aid,
        title = related.title,
        desc = "",
        pic = related.pic,
        owner = related.owner,
        stat = related.stat,
        pubdate = related.pubdate,
        pages = listOf(
            Page(duration = related.duration.toLong())
        )
    )
}
