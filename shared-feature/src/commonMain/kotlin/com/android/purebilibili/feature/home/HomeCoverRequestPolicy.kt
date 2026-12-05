package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverCacheKey
import kotlin.math.ceil
import kotlin.math.roundToInt

data class HomeCoverRequestSpec(
    val widthPx: Int,
    val heightPx: Int,
) {
    val cacheKeySuffix: String = "source_${widthPx}x$heightPx"

    fun resolveUrl(url: String?): String = homeBuildSizedImageUrl(url, widthPx = widthPx)
}

/** Shared identity for the visible cover and its ahead-of-scroll preload. */
data class HomeCoverImageSource(val url: String, val cacheKey: String)

fun resolveHomeCoverImageSource(
    video: VideoItem,
    useLowQualityCover: Boolean,
    requestSpec: HomeCoverRequestSpec? = null,
): HomeCoverImageSource = HomeCoverImageSource(
    url = requestSpec?.resolveUrl(video.pic)
        ?: homeResolveVideoCoverUrl(video.pic, useLowQuality = useLowQualityCover),
    cacheKey = resolveVideoCardCoverCacheKey(video, useLowQualityCover, requestSpec),
)

fun resolveHomeCoverRequestSpec(
    cardWidthDp: Float,
    density: Float,
    useLowQualityCover: Boolean,
    coverAspectRatio: Float,
): HomeCoverRequestSpec {
    val widthPx = if (useLowQualityCover) {
        240
    } else {
        val sampledWidthPx = ceil(cardWidthDp.coerceAtLeast(0f) * density.coerceAtLeast(0f)).toInt()
        (((sampledWidthPx + 31) / 32) * 32).coerceIn(64, 1280)
    }
    return HomeCoverRequestSpec(
        widthPx = widthPx,
        heightPx = if (coverAspectRatio > 0f) {
            (widthPx / coverAspectRatio).roundToInt().coerceAtLeast(1)
        } else {
            0
        },
    )
}
