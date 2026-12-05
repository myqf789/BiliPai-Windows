package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.ui.AppTopTabPresentation

internal data class VideoContentTabSwitchAnimationSpec(
    val durationMs: Int
)

internal fun resolveVideoContentTabSwitchAnimationSpec(
    presentation: AppTopTabPresentation,
    liquidGlassEnabled: Boolean = false,
): VideoContentTabSwitchAnimationSpec {
    // Glass reuses the moving dock even when the underlying native style is underline.
    // Keep native MD3/Miuix timing unchanged when glass is disabled.
    if (liquidGlassEnabled) return VideoContentTabSwitchAnimationSpec(durationMs = 360)
    return when (presentation) {
        AppTopTabPresentation.MOVING_CAPSULE -> VideoContentTabSwitchAnimationSpec(durationMs = 360)
        AppTopTabPresentation.MATERIAL_UNDERLINE,
        AppTopTabPresentation.TONAL_CAPSULE -> VideoContentTabSwitchAnimationSpec(durationMs = 300)
    }
}

/**
 * 评论列表是否贴顶（仅贴顶时才允许上滑展开分段；浏览中上滑只滚列表）。
 */
internal fun isVideoContentCommentListAtTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
): Boolean = firstVisibleItemIndex <= 0 && firstVisibleItemScrollOffset <= 0

internal fun shouldKeepVideoContentTabBarCollapse(
    settingEnabled: Boolean,
    selectedTabIndex: Int,
    commentPageIndex: Int = 1,
): Boolean = settingEnabled && selectedTabIndex == commentPageIndex

/**
 * 跟手折叠进度 0 = 全展开，1 = 全收起。
 * 由 [collapsePx] / [maxCollapsePx] 得到；列表已离开顶部时钳到 1，保证浏览评论时 chrome 收净。
 */
internal fun resolveVideoContentTabBarCollapseProgress(
    collapsePx: Float,
    maxCollapsePx: Float,
    selectedTabIndex: Int,
    listAtTop: Boolean,
    enabled: Boolean = true,
    commentPageIndex: Int = 1,
): Float {
    if (!enabled) return 0f
    if (selectedTabIndex != commentPageIndex) return 0f
    if (maxCollapsePx <= 0f) return 0f
    if (!listAtTop) return 1f
    return (collapsePx / maxCollapsePx).coerceIn(0f, 1f)
}

internal data class VideoContentTabBarCollapseScrollUpdate(
    val nextCollapsePx: Float,
    val consumedY: Float,
)

/**
 * Nested preScroll：评论 Tab 下先折叠/展开分段，再把剩余位移交给列表。
 * - availableY < 0（上滑内容）：先增加 collapse（收起），可随时反向打断
 * - availableY > 0 且列表贴顶：先减少 collapse（展开），可随时反向打断
 */
internal fun reduceVideoContentTabBarCollapseOnPreScroll(
    collapsePx: Float,
    maxCollapsePx: Float,
    availableY: Float,
    listAtTop: Boolean,
    enabled: Boolean,
): VideoContentTabBarCollapseScrollUpdate? {
    if (!enabled || maxCollapsePx <= 0f || availableY == 0f) return null
    val clampedCollapse = collapsePx.coerceIn(0f, maxCollapsePx)
    if (availableY < 0f) {
        val room = maxCollapsePx - clampedCollapse
        if (room <= 0f) return null
        val take = minOf(-availableY, room)
        if (take <= 0f) return null
        return VideoContentTabBarCollapseScrollUpdate(
            nextCollapsePx = clampedCollapse + take,
            consumedY = -take,
        )
    }
    if (!listAtTop || clampedCollapse <= 0f) return null
    val take = minOf(availableY, clampedCollapse)
    if (take <= 0f) return null
    return VideoContentTabBarCollapseScrollUpdate(
        nextCollapsePx = clampedCollapse - take,
        consumedY = take,
    )
}

/**
 * Nested postScroll：列表已贴顶后仍有未消费的上滑余量时，继续展开分段（fling 回顶可跟手展完）。
 */
internal fun reduceVideoContentTabBarCollapseOnPostScroll(
    collapsePx: Float,
    maxCollapsePx: Float,
    availableY: Float,
    listAtTop: Boolean,
    enabled: Boolean,
): VideoContentTabBarCollapseScrollUpdate? {
    if (!enabled || maxCollapsePx <= 0f || availableY <= 0f || !listAtTop) return null
    val clampedCollapse = collapsePx.coerceIn(0f, maxCollapsePx)
    if (clampedCollapse <= 0f) return null
    val take = minOf(availableY, clampedCollapse)
    if (take <= 0f) return null
    return VideoContentTabBarCollapseScrollUpdate(
        nextCollapsePx = clampedCollapse - take,
        consumedY = take,
    )
}

internal fun resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
    collapsePx: Float,
    maxCollapsePx: Float,
    listAtTop: Boolean,
    enabled: Boolean,
    returningToTop: Boolean = false,
): Float {
    if (!enabled || maxCollapsePx <= 0f) return 0f
    if (!listAtTop) return maxCollapsePx
    if (returningToTop) return 0f
    return collapsePx.coerceIn(0f, maxCollapsePx)
}
