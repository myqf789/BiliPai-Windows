package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.home.HomeFeedCardLayout
import com.android.purebilibili.feature.home.resolveHomeFeedCardLayout

/** PiliPlus horizontal cards use a 16:10 cover. */
internal const val RELATED_VIDEO_CARD_COVER_ASPECT_RATIO = 16f / 10f

internal const val RELATED_VIDEO_GRID_COLUMNS = 1

@Composable
internal fun rememberRelatedVideoCardLayout(): HomeFeedCardLayout {
    LocalRelatedVideoCardLayout.current?.let { return it }
    val context = LocalPlatformContext.current
    val homeFeedCardStyle by SettingsManager
        .getHomeFeedCardStyle(context)
        .collectAsStateWithLifecycle(initialValue = HomeFeedCardStyle.CURRENT)
    return remember(homeFeedCardStyle) {
        resolveHomeFeedCardLayout(homeFeedCardStyle)
    }
}

/** 详情加载、占位交接和真实推荐共用页面已读取的卡片样式。 */
internal val LocalRelatedVideoCardLayout = staticCompositionLocalOf<HomeFeedCardLayout?> { null }

internal const val RELATED_VIDEO_SKELETON_ROW_COUNT = 3

/** 点击前同步读取父页的跳转锁，避免被拒绝的连点先覆盖来源卡片快照。 */
internal val LocalRelatedVideoNavigationAllowed = compositionLocalOf<() -> Boolean> { { true } }
