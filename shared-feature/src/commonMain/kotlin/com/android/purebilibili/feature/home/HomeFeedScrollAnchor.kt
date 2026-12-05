package com.android.purebilibili.feature.home

import kotlinx.serialization.Serializable

@Serializable
data class HomeFeedScrollAnchor(
    val key: String,
    val scrollOffsetDp: Float,
    val regularLayout: Boolean,
    val viewportWidthPx: Int,
    val columns: Int,
    val density: Float,
    val fontScale: Float,
)
