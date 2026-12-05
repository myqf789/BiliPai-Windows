package com.android.purebilibili.feature.video.screen

/**
 * 播放器顶部控件是否应避让系统状态栏。
 *
 * - 状态栏可见（普通详情和「播放页沉浸状态栏」）→ 必须 padding，防重叠
 * - 状态栏已隐藏（横屏全屏 / 竖屏全屏）→ 不 padding，保持贴顶沉浸
 */
internal fun shouldApplyStatusBarPaddingToVideoPlayerChrome(
    statusBarVisible: Boolean,
): Boolean = statusBarVisible

internal fun resolveIsPlayerCollapsed(
    swipeHidePlayerEnabled: Boolean,
    playerHeightOffsetPx: Float,
    videoHeightPx: Float,
    collapseTolerancePx: Float = 10f
): Boolean {
    if (!swipeHidePlayerEnabled) return false
    return playerHeightOffsetPx <= (-videoHeightPx + collapseTolerancePx)
}
