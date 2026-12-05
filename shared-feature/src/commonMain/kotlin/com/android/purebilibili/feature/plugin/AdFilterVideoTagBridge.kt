package com.android.purebilibili.feature.plugin

import com.android.purebilibili.data.model.response.VideoItem

internal expect suspend fun filterEnabledAdPluginVideoTagsByIndex(
    items: List<VideoItem>,
    bvids: List<String>,
): Set<Int>?

internal suspend fun <T> filterVideoTagMatches(
    items: List<T>,
    bvid: (T) -> String,
    asVideoItem: (T) -> VideoItem,
): List<T> {
    if (items.isEmpty()) return items
    val keptIndices = filterEnabledAdPluginVideoTagsByIndex(
        items = items.map(asVideoItem),
        bvids = items.map(bvid),
    ) ?: return items
    return items.filterIndexed { index, _ -> index in keptIndices }
}
