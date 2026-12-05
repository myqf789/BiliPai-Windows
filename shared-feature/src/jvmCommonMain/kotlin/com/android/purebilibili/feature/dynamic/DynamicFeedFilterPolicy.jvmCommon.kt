package com.android.purebilibili.feature.dynamic

import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.repository.recordFilteredDynamic

internal fun recordFilteredDynamicFeedTypeHits(
    items: List<DynamicItem>,
    filter: DynamicFeedFilterState,
) {
    if (!filter.hasTypeFilter || items.isEmpty()) return
    for (item in items) {
        val reason = resolveDynamicTypeFilterReason(item, filter) ?: continue
        recordFilteredDynamic(item, reason)
    }
}
