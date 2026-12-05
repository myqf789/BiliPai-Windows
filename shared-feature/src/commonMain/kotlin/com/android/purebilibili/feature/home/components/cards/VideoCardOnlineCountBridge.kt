package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import com.android.purebilibili.data.model.response.VideoItem

@Composable
expect fun rememberVideoCardOnlineCount(
    video: VideoItem,
    showOnlineCount: Boolean,
    isVisibleInWindow: Boolean = true,
): String
