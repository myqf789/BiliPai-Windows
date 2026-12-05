package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.data.model.response.VideoItem

internal actual suspend fun filterEnabledAdPluginVideoTagsByIndex(
    items: List<VideoItem>,
    bvids: List<String>,
): Set<Int>? {
    PluginManager.awaitPluginReady(BuiltinPluginIds.AD_FILTER)
    val plugin = PluginManager.getEnabledPlugin(AdFilterPlugin::class) ?: return null
    val indices = items.indices.toList()
    val kept = plugin.filterVideoTags(
        items = indices,
        bvid = { bvids[it] },
        asVideoItem = { items[it] },
    )
    return if (kept.size == items.size) null else kept.toHashSet()
}
