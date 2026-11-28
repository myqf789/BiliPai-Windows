package com.android.purebilibili.core.util

import com.android.purebilibili.core.bridge.AnalyticsShareHooks
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object ShareUtils {
    private val TRACKING_PARAMS = setOf(
        "spm_id_from", "from_spmid", "from_source", "share_source", "share_medium",
        "share_plat", "share_session_id", "share_tag", "share_from", "share_times",
        "timestamp", "unique_k", "vd_source", "from", "seid", "bbid", "ts",
        "is_story_h5", "mid", "plat_id", "buvid", "up_id", "session_id"
    )

    fun cleanBilibiliUrl(bvid: String): String = "https://www.bilibili.com/video/$bvid"

    fun cleanUrl(url: String): String {
        return try {
            val uri = URI(url)
            val rawQuery = uri.rawQuery ?: return url
            val keptParams = rawQuery.split('&').filter { it.isNotEmpty() }.filter { pair ->
                val rawKey = pair.substringBefore('=')
                val key = runCatching { URLDecoder.decode(rawKey, StandardCharsets.UTF_8.name()) }.getOrDefault(rawKey)
                key.lowercase() !in TRACKING_PARAMS
            }
            val cleanQuery = if (keptParams.isEmpty()) null else keptParams.joinToString("&")
            URI(uri.scheme, uri.authority, uri.path, cleanQuery, uri.fragment).toASCIIString()
        } catch (_: Exception) {
            url
        }
    }

    fun shareVideo(context: PlatformContext, title: String, bvid: String) {
        val cleanUrl = cleanBilibiliUrl(bvid)
        val shareText = "$title\n$cleanUrl"
        if (PlatformShareBridge.shareText(context, shareText, title.ifBlank { "分享视频" })) {
            AnalyticsShareHooks.logShare(bvid, "system_share")
        }
    }

    fun shareCollection(context: PlatformContext, title: String, mid: Long, seasonId: Long) {
        val url = "https://space.bilibili.com/$mid/channel/collectiondetail?sid=$seasonId"
        PlatformShareBridge.shareText(context, "$title\n$url", title.ifBlank { "分享合集" })
    }

    fun shareText(
        context: PlatformContext,
        subject: String,
        text: String,
        chooserTitle: String = "分享",
    ) {
        PlatformShareBridge.shareText(context, text, subject.ifBlank { chooserTitle })
    }

    fun shareBangumi(context: PlatformContext, title: String, seasonId: Long, epId: Long? = null) {
        val url = if (epId != null) {
            "https://www.bilibili.com/bangumi/play/ep$epId"
        } else {
            "https://www.bilibili.com/bangumi/play/ss$seasonId"
        }
        PlatformShareBridge.shareText(context, "$title\n$url", title.ifBlank { "分享" })
    }
}
