package com.android.purebilibili.navigation

import com.android.purebilibili.feature.home.components.BottomNavItem

const val BOTTOM_BAR_MAX_VISIBLE_ITEMS = 5

fun resolveVisibleBottomBarItems(
    orderedVisibleTabIds: List<String>,
): List<BottomNavItem> {
    return orderedVisibleTabIds
        .mapNotNull { id -> BottomNavItem.entries.find { it.name == id } }
        .distinct()
        .take(BOTTOM_BAR_MAX_VISIBLE_ITEMS)
        .ifEmpty { listOf(BottomNavItem.HOME) }
}
