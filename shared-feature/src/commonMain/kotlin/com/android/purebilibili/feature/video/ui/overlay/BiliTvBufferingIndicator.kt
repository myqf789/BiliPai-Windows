package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppText

/** 播放器起播与再缓冲共用同一套小电视动画和文案。 */
@Composable
internal fun PlayerLoadingIndicator(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        BiliTvAnimatedBufferingIndicator(tint = tint, size = size)
        AppText(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** 保持既有调用名，内部与起播指示器使用同一套动画和文案。 */
@Composable
internal fun BiliTvBufferingIndicator(
    tint: Color,
    modifier: Modifier = Modifier,
    bufferedProvider: () -> Long = { 0L },
) {
    PlayerLoadingIndicator(
        label = if (bufferedProvider() > 0L) "正在缓冲" else "正在加载",
        tint = tint,
        modifier = modifier.padding(20.dp),
    )
}
