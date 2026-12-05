package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.live.rememberLiveCardContainerTransition
import com.android.purebilibili.navigation3.BiliPaiNavKey

/** 卡片详情进入导航栈，来源捕获失败时仍执行普通导航，不回退旧共享元素动画。 */
val LocalNativeCardNavigate = staticCompositionLocalOf<((BiliPaiNavKey) -> Unit)?> { null }

/** 内容卡片只跟随视频卡片动效开关，不依赖设置页容器动画。 */
val LocalNativeArticleCardMotionEnabled = staticCompositionLocalOf { false }

/** 空间商品与通用卡片容器转场开关，供 `commonMain` 与 `feature/space` 共用。 */
val LocalShopContainerMotionEnabled = staticCompositionLocalOf { false }

@Composable
fun rememberNativeCardContainerTransition(
    target: BiliPaiNavKey,
    onClick: () -> Unit,
    enabled: Boolean = true,
    cornerRadius: Dp = 12.dp,
): com.android.purebilibili.feature.live.LiveCardContainerTransition {
    val resolvedTarget = com.android.purebilibili.feature.bangumi.resolveBangumiPlaybackEntry(target)
    val transition = rememberLiveCardContainerTransition(
        roomId = 0,
        title = "",
        hostName = "",
        color = MaterialTheme.colorScheme.surface,
        cornerRadius = cornerRadius,
        containerTarget = resolvedTarget,
        enabled = enabled && LocalNativeCardNavigate.current != null &&
            (if (resolvedTarget is BiliPaiNavKey.ArticleDetail || resolvedTarget is BiliPaiNavKey.DynamicDetail ||
                resolvedTarget is BiliPaiNavKey.BangumiPlayer) {
                LocalNativeArticleCardMotionEnabled.current
            } else LocalShopContainerMotionEnabled.current),
        onClick = LocalNativeCardNavigate.current?.let { navigate -> { navigate(resolvedTarget) } } ?: onClick,
    )
    return transition
}
