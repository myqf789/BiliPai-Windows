package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable

@Composable
internal expect fun subReplyThreadToggleLabel(
    collapsed: Boolean,
    descendantCount: Int,
): String
