package com.android.purebilibili.feature.home.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.resolveAppBookmarkIcon
import com.android.purebilibili.core.ui.resolveAppDynamicIcon
import com.android.purebilibili.core.ui.resolveAppFolderIcon
import com.android.purebilibili.core.ui.resolveAppHomeIcon
import com.android.purebilibili.core.ui.resolveAppMusicIcon
import com.android.purebilibili.core.ui.resolveAppPlayIcon
import com.android.purebilibili.core.ui.resolveAppSettingsIcon
import com.android.purebilibili.core.ui.resolveAppTvIcon
import com.android.purebilibili.core.ui.resolveAppWatchLaterIcon
import com.android.purebilibili.feature.common.FeatureDrawableIcons

private val phBookmarks24Icon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ph_bookmarks_24",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 256f,
        viewportHeight = 256f,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M192,24H96A16,16,0,0,0,80,40V56H64A16,16,0,0,0,48,72V224a8,8,0,0,0,12.65,6.51L112,193.83l51.36,36.68A8,8,0,0,0,176,224V184.69l19.35,13.82A8,8,0,0,0,208,192V40A16,16,0,0,0,192,24ZM160,208.46l-43.36-31a8,8,0,0,0-9.3,0L64,208.45V72h96Zm32-32L176,165V72a16,16,0,0,0-16-16H96V40h96Z"
            ).toNodes(),
            pathFillType = PathFillType.NonZero,
            fill = SolidColor(Color.Black),
            stroke = null,
            strokeLineWidth = 0f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
        )
    }.build()
}

private enum class HomeNavigationIconRole {
    HOME,
    DYNAMIC,
    STORY,
    HISTORY,
    LISTEN_VIDEO,
    PROFILE,
    FAVORITE,
    FAVORITE_SUBSCRIBED,
    LIVE,
    WATCH_LATER,
    SETTINGS,
    PLUGINS,
    FOLLOW,
    POPULAR,
    ANIME,
    GAME,
    PARTITION,
    KNOWLEDGE,
    TECH,
    SUBSCRIPTIONS,
}

enum class HomeNavigationIconSource {
    MIUIX,
}

private fun resolveHomeNavigationIconRole(tabId: String): HomeNavigationIconRole = when (tabId.trim().uppercase()) {
    "HOME", "RECOMMEND" -> HomeNavigationIconRole.HOME
    "DYNAMIC" -> HomeNavigationIconRole.DYNAMIC
    "STORY" -> HomeNavigationIconRole.STORY
    "HISTORY" -> HomeNavigationIconRole.HISTORY
    "LISTEN_VIDEO" -> HomeNavigationIconRole.LISTEN_VIDEO
    "PROFILE" -> HomeNavigationIconRole.PROFILE
    "FAVORITE" -> HomeNavigationIconRole.FAVORITE
    "FAVORITE_SUBSCRIBED" -> HomeNavigationIconRole.FAVORITE_SUBSCRIBED
    "LIVE" -> HomeNavigationIconRole.LIVE
    "WATCHLATER", "WATCH_LATER" -> HomeNavigationIconRole.WATCH_LATER
    "SETTINGS" -> HomeNavigationIconRole.SETTINGS
    "PLUGINS" -> HomeNavigationIconRole.PLUGINS
    "FOLLOW" -> HomeNavigationIconRole.FOLLOW
    "POPULAR" -> HomeNavigationIconRole.POPULAR
    "ANIME" -> HomeNavigationIconRole.ANIME
    "GAME" -> HomeNavigationIconRole.GAME
    "PARTITION" -> HomeNavigationIconRole.PARTITION
    "KNOWLEDGE" -> HomeNavigationIconRole.KNOWLEDGE
    "TECH" -> HomeNavigationIconRole.TECH
    "SUBSCRIPTIONS" -> HomeNavigationIconRole.SUBSCRIPTIONS
    else -> HomeNavigationIconRole.HOME
}

fun resolveMiuixPreferredHomeNavigationIconSource(
    tabId: String,
): HomeNavigationIconSource {
    resolveHomeNavigationIconRole(tabId)
    return HomeNavigationIconSource.MIUIX
}

/**
 * 首页底栏、侧栏和顶部分区的唯一图标入口。
 */
@Composable
fun resolveMiuixPreferredHomeNavigationIcon(
    tabId: String,
    selected: Boolean = false,
): ImageVector {
    val role = resolveHomeNavigationIconRole(tabId)
    return resolveMiuixHomeNavigationIcon(role, selected)
}

/** Top tabs share the same selected glyph for the same role. */
private fun resolveMiuixNavigationFilledVector(role: HomeNavigationIconRole): ImageVector? = when (role) {
    HomeNavigationIconRole.HOME -> FeatureDrawableIcons.ms_home_fill_24
    HomeNavigationIconRole.DYNAMIC -> FeatureDrawableIcons.bp_nav_community_filled_24
    HomeNavigationIconRole.STORY, HomeNavigationIconRole.ANIME -> FeatureDrawableIcons.ic_home_nav_story_filled
    HomeNavigationIconRole.HISTORY -> FeatureDrawableIcons.ms_history_fill_24
    HomeNavigationIconRole.LISTEN_VIDEO -> FeatureDrawableIcons.bp_nav_music_filled_24
    HomeNavigationIconRole.PROFILE -> FeatureDrawableIcons.ic_home_nav_profile_filled
    HomeNavigationIconRole.FAVORITE -> FeatureDrawableIcons.bp_nav_favorite_filled_24
    HomeNavigationIconRole.FAVORITE_SUBSCRIBED -> phBookmarks24Icon
    HomeNavigationIconRole.LIVE -> FeatureDrawableIcons.ic_home_nav_live_filled
    HomeNavigationIconRole.WATCH_LATER -> FeatureDrawableIcons.ms_watch_later_fill_24
    HomeNavigationIconRole.SETTINGS -> null
    HomeNavigationIconRole.PLUGINS -> FeatureDrawableIcons.bp_nav_folder_filled_24
    HomeNavigationIconRole.FOLLOW -> FeatureDrawableIcons.ms_person_fill_24
    HomeNavigationIconRole.POPULAR -> FeatureDrawableIcons.ms_trending_up_fill_24
    HomeNavigationIconRole.GAME -> FeatureDrawableIcons.bp_nav_store_filled_24
    HomeNavigationIconRole.PARTITION -> FeatureDrawableIcons.ms_grid_view_fill_24
    HomeNavigationIconRole.KNOWLEDGE -> FeatureDrawableIcons.bp_nav_notes_filled_24
    HomeNavigationIconRole.TECH -> FeatureDrawableIcons.bp_nav_palette_filled_24
    HomeNavigationIconRole.SUBSCRIPTIONS -> FeatureDrawableIcons.ms_rss_feed_24
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun resolveMiuixBottomNavigationIcon(
    item: BottomNavItem,
    selected: Boolean,
): ImageVector = when (item) {
    BottomNavItem.HOME -> resolveAppHomeIcon()
    BottomNavItem.DYNAMIC -> resolveAppDynamicIcon()
    BottomNavItem.STORY -> resolveAppPlayIcon()
    BottomNavItem.HISTORY -> FeatureDrawableIcons.bp_nav_history_outline_24
    BottomNavItem.LISTEN_VIDEO -> resolveAppMusicIcon()
    BottomNavItem.PROFILE -> Icons.Outlined.PersonOutline
    BottomNavItem.FAVORITE -> resolveAppBookmarkIcon()
    BottomNavItem.FAVORITE_SUBSCRIBED -> phBookmarks24Icon
    BottomNavItem.SUBSCRIPTIONS -> FeatureDrawableIcons.ms_rss_feed_24
    BottomNavItem.LIVE -> resolveAppTvIcon()
    BottomNavItem.WATCHLATER -> resolveAppWatchLaterIcon()
    BottomNavItem.SETTINGS -> resolveAppSettingsIcon()
    BottomNavItem.PLUGINS -> resolveAppFolderIcon()
}

@Composable
private fun resolveMiuixHomeNavigationIcon(
    role: HomeNavigationIconRole,
    selected: Boolean,
): ImageVector {
    if (selected) {
        val filledVector = resolveMiuixNavigationFilledVector(role)
        if (filledVector != null) return filledVector
    }
    return when (role) {
        HomeNavigationIconRole.HOME -> FeatureDrawableIcons.bp_nav_home_outline_24
        HomeNavigationIconRole.DYNAMIC -> resolveAppDynamicIcon()
        HomeNavigationIconRole.STORY -> resolveAppPlayIcon()
        HomeNavigationIconRole.HISTORY -> FeatureDrawableIcons.bp_nav_history_outline_24
        HomeNavigationIconRole.LISTEN_VIDEO -> resolveAppMusicIcon()
        HomeNavigationIconRole.PROFILE -> Icons.Outlined.PersonOutline
        HomeNavigationIconRole.FAVORITE -> resolveAppBookmarkIcon()
        HomeNavigationIconRole.FAVORITE_SUBSCRIBED -> phBookmarks24Icon
        HomeNavigationIconRole.LIVE -> resolveAppTvIcon()
        HomeNavigationIconRole.WATCH_LATER -> resolveAppWatchLaterIcon()
        HomeNavigationIconRole.SETTINGS -> resolveAppSettingsIcon()
        HomeNavigationIconRole.PLUGINS -> resolveAppFolderIcon()
        HomeNavigationIconRole.FOLLOW -> Icons.Outlined.People
        HomeNavigationIconRole.POPULAR -> Icons.AutoMirrored.Outlined.TrendingUp
        HomeNavigationIconRole.ANIME -> resolveAppPlayIcon()
        HomeNavigationIconRole.GAME -> Icons.Outlined.SportsEsports
        HomeNavigationIconRole.PARTITION -> Icons.Outlined.GridView
        HomeNavigationIconRole.KNOWLEDGE -> Icons.AutoMirrored.Outlined.MenuBook
        HomeNavigationIconRole.TECH -> Icons.Outlined.Palette
        HomeNavigationIconRole.SUBSCRIPTIONS -> FeatureDrawableIcons.ms_rss_feed_24
    }
}
