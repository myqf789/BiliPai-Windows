package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 视频播放共用的小电视动画；仅改变图案和文案，不叠加背景遮罩。 */
@Composable
internal expect fun BiliTvAnimatedBufferingIndicator(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
)
