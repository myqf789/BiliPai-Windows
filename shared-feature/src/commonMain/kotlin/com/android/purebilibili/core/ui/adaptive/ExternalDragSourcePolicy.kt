package com.android.purebilibili.core.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import kotlin.math.abs

private const val DRAG_SHARE_TITLE_MAX_LENGTH = 48
val INTERNAL_EXTERNAL_DRAG_LOCAL_STATE = Any()
val LocalExternalDragShareEnabled = staticCompositionLocalOf { true }

fun buildUrlDragShareText(
    url: String,
    title: String = "",
): String? {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return null
    val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(DRAG_SHARE_TITLE_MAX_LENGTH)
    return if (cleanTitle.isEmpty()) cleanUrl else "$cleanTitle $cleanUrl"
}

fun buildVideoDragShareText(
    bvid: String,
    title: String = "",
): String? {
    val cleanBvid = bvid.trim()
    if (cleanBvid.isEmpty()) return null
    return buildUrlDragShareText(
        url = "https://www.bilibili.com/video/$cleanBvid",
        title = title,
    )
}

fun buildDynamicDragShareText(
    dynamicId: String,
    summary: String = "",
): String? {
    val cleanId = dynamicId.trim()
    if (cleanId.isEmpty()) return null
    return buildUrlDragShareText(
        url = "https://t.bilibili.com/$cleanId",
        title = summary,
    )
}

fun buildLiveDragShareText(
    roomId: Long,
    title: String = "",
): String? {
    if (roomId <= 0L) return null
    return buildUrlDragShareText(
        url = "https://live.bilibili.com/$roomId",
        title = title,
    )
}

fun shouldEnableExternalDragSource(
    adaptiveInfo: AppWindowAdaptiveInfo,
): Boolean = adaptiveInfo.precisePointerConnected

/**
 * 仅在水平位移明显占主导且超过 1.5 倍 touchSlop 时发起跨应用拖出，
 * 避免鼠标左键上下拖拽滚动列表时误触发系统拖拽。
 */
fun shouldStartExternalDrag(
    dx: Float,
    dy: Float,
    touchSlop: Float,
): Boolean {
    val absDx = abs(dx)
    val absDy = abs(dy)
    return absDx >= touchSlop * 1.5f && absDx > absDy * 1.25f
}

/**
 * 鼠标或手写笔主键拖动超过 touchSlop 时发起系统级跨应用文本拖拽。
 * 不拦截触屏点击、列表滚动或长按上下文菜单。
 */
@Composable
expect fun Modifier.adaptiveExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
    enabled: Boolean = shouldEnableExternalDragSource(LocalAppWindowAdaptiveInfo.current),
): Modifier

/**
 * 面向分享预览卡等无滚动/无长按菜单冲突组件的触屏长按跨应用文本拖拽（兼容中转站、原子岛、任意门与分屏拖放）。
 */
@Composable
expect fun Modifier.touchLongPressExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
    enabled: Boolean = true,
): Modifier
