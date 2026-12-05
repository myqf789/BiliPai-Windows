package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable

@Composable
internal actual fun subReplyThreadToggleLabel(
    collapsed: Boolean,
    descendantCount: Int,
): String = if (collapsed) {
    "展开 $descendantCount 条回复"
} else {
    "收起回复"
}
