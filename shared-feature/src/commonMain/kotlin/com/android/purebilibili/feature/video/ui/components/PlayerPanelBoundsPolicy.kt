package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

/** 弹窗按实际可用窗口与测量尺寸定位，不能假定它与播放器宿主窗口一样大。 */
fun resolvePlayerPanelPopupPosition(
    bounds: IntRect,
    windowSize: IntSize,
    popupContentSize: IntSize,
    bottomAligned: Boolean = false,
): IntOffset = IntOffset(
    x = (bounds.right - popupContentSize.width).coerceIn(
        0, (windowSize.width - popupContentSize.width).coerceAtLeast(0),
    ),
    // 竖屏按实际测量高度贴底；横屏侧栏保留顶部锚点。
    y = (if (bottomAligned) bounds.bottom - popupContentSize.height else bounds.top)
        .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
)

/** Window coordinates. Inline panels occupy detail space, never the playing video. */
fun resolvePlayerPanelBounds(
    safe: IntRect,
    player: IntRect?,
    isFullscreen: Boolean,
    landscape: Boolean,
    maxSideWidth: Int,
    maxBottomHeight: Int? = null,
): IntRect {
    if (!isFullscreen && player != null) {
        if (landscape && player.right < safe.right) {
            val left = player.right.coerceIn(safe.left, safe.right)
            if (left < safe.right) return IntRect(left, safe.top, safe.right, safe.bottom)
        }
        if (!landscape && player.bottom < safe.bottom) {
            val heightLimit = maxBottomHeight?.coerceIn(0, safe.height) ?: safe.height
            val top = maxOf(player.bottom, safe.bottom - heightLimit).coerceIn(safe.top, safe.bottom)
            if (top < safe.bottom) return IntRect(safe.left, top, safe.right, safe.bottom)
        }
    }
    return if (landscape) {
        val width = minOf(safe.width / 2, maxSideWidth.coerceAtLeast(0))
        IntRect(safe.right - width, safe.top, safe.right, safe.bottom)
    } else {
        val height = minOf((safe.height * 0.7f).toInt(), maxBottomHeight?.coerceIn(0, safe.height) ?: safe.height)
        IntRect(safe.left, safe.bottom - height, safe.right, safe.bottom)
    }
}
