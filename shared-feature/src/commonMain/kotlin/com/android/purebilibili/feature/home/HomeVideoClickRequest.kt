package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.VideoItem

enum class HomeVideoClickSource {
    GRID,
    TODAY_WATCH,
    PREVIEW
}

data class HomeVideoClickRequest(
    val bvid: String,
    val dynamicId: String = "",
    val cid: Long = 0L,
    val coverUrl: String = "",
    val isVerticalVideo: Boolean = false,
    val source: HomeVideoClickSource = HomeVideoClickSource.GRID,
    val sourceRoute: String? = null,
    val episodeId: Long = 0L,
    val title: String = "",
)

fun resolveHomeCategoryVideoSourceRoute(category: HomeCategory): String =
    "home?category=${category.name}"

fun VideoItem.resolveIsVerticalForNavigation(): Boolean =
    homeCachedVerticalFlag(bvid) ?: isVertical
