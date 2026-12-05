package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.components.VideoStatusBadges
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.ViewInfo

/** 展示层只按当前条目补全状态；失败保留已有标签，不给整个合集推断权限。 */
@Composable
internal expect fun CollectionAccessBadge(
    episode: UgcEpisode,
    modifier: Modifier = Modifier,
    knownDetail: ViewInfo? = null,
)

/** 封面权限标记沿用视频卡片的语义角标，由调用方放置在时长之外。 */
@Composable
internal fun CollectionAccessBadge(label: String?, modifier: Modifier = Modifier) {
    if (label.isNullOrBlank()) return
    VideoStatusBadges(labels = listOf(label), modifier = modifier)
}
