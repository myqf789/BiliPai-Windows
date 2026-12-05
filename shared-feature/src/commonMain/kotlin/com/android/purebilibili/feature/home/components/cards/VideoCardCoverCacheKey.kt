package com.android.purebilibili.feature.home.components.cards

import com.android.purebilibili.core.ui.transition.resolveVideoSharedCoverCacheKey
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.HomeCoverRequestSpec

internal fun resolveVideoCardCoverCacheKey(
    video: VideoItem,
    useLowQualityCover: Boolean,
    requestSpec: HomeCoverRequestSpec? = null,
): String {
    val normalizedIdentity = video.bvid.trim().ifEmpty {
        video.pic.trim().ifEmpty {
            "fallback_${video.id.coerceAtLeast(0L)}_${video.cid.coerceAtLeast(0L)}_${video.title.hashCode()}"
        }
    }
    val baseKey = resolveVideoSharedCoverCacheKey(normalizedIdentity, useLowQualityCover)
    // The same video may have distinct feed and archive cover assets.
    return requestSpec?.let { "$baseKey|${video.pic.trim()}|${it.cacheKeySuffix}" } ?: baseKey
}
