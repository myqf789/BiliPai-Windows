package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import com.android.purebilibili.data.model.response.VideoItem

@Composable
expect fun rememberVideoCardPublishTimeText(
    video: VideoItem,
    enabled: Boolean,
    isVisibleInWindow: Boolean,
): String
