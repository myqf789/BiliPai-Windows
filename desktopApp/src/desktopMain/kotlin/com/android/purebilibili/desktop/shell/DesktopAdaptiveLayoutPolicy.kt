package com.android.purebilibili.desktop.shell

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.navigation.SidebarPlacement
import com.android.purebilibili.core.util.AppDisplayContext
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.WindowSizeClass
import com.android.purebilibili.core.util.resolveWindowHeightSizeClass
import com.android.purebilibili.core.util.resolveWindowWidthSizeClass
import com.android.purebilibili.navigation3.BiliPaiNavKey

enum class DesktopNavDestination(
    val id: String,
    val label: String,
    val tooltip: String,
    val navKey: BiliPaiNavKey,
) {
    HOME(
        id = "home",
        label = "首页",
        tooltip = "首页推荐与分区",
        navKey = BiliPaiNavKey.MainHost,
    ),
    DYNAMIC(
        id = "dynamic",
        label = "动态",
        tooltip = "关注动态",
        navKey = BiliPaiNavKey.Dynamic,
    ),
    LISTEN_VIDEO(
        id = "listen",
        label = "听视频",
        tooltip = "低功耗音频模式 (vid=no, vo=null)",
        navKey = BiliPaiNavKey.ListenVideo,
    ),
    LIVE(
        id = "live",
        label = "直播",
        tooltip = "直播列表与关注直播",
        navKey = BiliPaiNavKey.LiveList,
    ),
    DOWNLOADS(
        id = "downloads",
        label = "缓存",
        tooltip = "离线缓存 (data/downloads)",
        navKey = BiliPaiNavKey.DownloadList,
    ),
    LIBRARY(
        id = "library",
        label = "我的",
        tooltip = "收藏 / 历史 / 稍后再看",
        navKey = BiliPaiNavKey.Favorite,
    ),
    MESSAGES(
        id = "messages",
        label = "消息",
        tooltip = "收件箱与私信通知",
        navKey = BiliPaiNavKey.Inbox,
    ),
    PLUGINS(
        id = "plugins",
        label = "插件",
        tooltip = "插件与 JS/皮肤沙盒",
        navKey = BiliPaiNavKey.PluginsSettings(),
    ),
    SETTINGS(
        id = "settings",
        label = "设置",
        tooltip = "桌面性能、存储与外观设置",
        navKey = BiliPaiNavKey.Settings,
    ),
    PLAYER(
        id = "player",
        label = "播放",
        tooltip = "libmpv 零拷贝播放器",
        navKey = BiliPaiNavKey.VideoDetail(bvid = "desktop-player"),
    ),
}

enum class DesktopNarrowPaneTab(val label: String) {
    VIDEO("视频画面"),
    COMMENTS_AND_RECS("评论 / 推荐 / 控制"),
}

enum class DesktopDualPaneSideTab(val label: String) {
    COMMENTS("评论区"),
    RECOMMENDATIONS("相关推荐"),
    CONTROLS("播放控制"),
}

enum class DesktopNavigationBarLayoutMode {
    LEFT_SIDEBAR,
    RIGHT_SIDEBAR,
    BOTTOM_DOCK,
}

data class DesktopAdaptiveLayoutSpec(
    val widthDp: Dp,
    val isDualPane: Boolean,
    val railExpanded: Boolean,
    val sidebarWidthDp: Dp,
)

object DesktopAdaptiveLayoutPolicy {
    val DUAL_PANE_BREAKPOINT_DP: Dp = 960.dp
    val EXPANDED_RAIL_BREAKPOINT_DP: Dp = 1280.dp
    val COMPACT_RAIL_WIDTH_DP: Dp = 72.dp
    val SIDEBAR_WIDTH_DP: Dp = 352.dp

    fun isDualPaneWidth(widthDp: Dp): Boolean = widthDp >= DUAL_PANE_BREAKPOINT_DP

    fun resolveNavigationLayoutMode(
        navigationSettings: AppNavigationSettings,
        @Suppress("UNUSED_PARAMETER") homeSettings: HomeSettings = HomeSettings(),
    ): DesktopNavigationBarLayoutMode {
        return if (navigationSettings.tabletUseSidebar) {
            when (navigationSettings.sidebarPlacement) {
                SidebarPlacement.Right -> DesktopNavigationBarLayoutMode.RIGHT_SIDEBAR
                SidebarPlacement.Left -> DesktopNavigationBarLayoutMode.LEFT_SIDEBAR
            }
        } else {
            when (navigationSettings.phoneDockPlacement) {
                PhoneDockPlacement.Left -> DesktopNavigationBarLayoutMode.LEFT_SIDEBAR
                PhoneDockPlacement.Right -> DesktopNavigationBarLayoutMode.RIGHT_SIDEBAR
                PhoneDockPlacement.Horizontal -> DesktopNavigationBarLayoutMode.BOTTOM_DOCK
            }
        }
    }

    fun resolveLayoutSpec(widthDp: Dp): DesktopAdaptiveLayoutSpec {
        val dualPane = isDualPaneWidth(widthDp)
        return DesktopAdaptiveLayoutSpec(
            widthDp = widthDp,
            isDualPane = dualPane,
            railExpanded = widthDp >= EXPANDED_RAIL_BREAKPOINT_DP,
            sidebarWidthDp = if (dualPane) SIDEBAR_WIDTH_DP else widthDp,
        )
    }

    fun resolveAdaptiveInfo(widthDp: Dp, heightDp: Dp): AppWindowAdaptiveInfo {
        val widthClass = resolveWindowWidthSizeClass(widthDp)
        val heightClass = resolveWindowHeightSizeClass(heightDp)
        val sizeClass = WindowSizeClass(
            widthSizeClass = widthClass,
            heightSizeClass = heightClass,
            widthDp = widthDp,
            heightDp = heightDp,
            deviceWidthSizeClass = widthClass,
        )
        return AppWindowAdaptiveInfo(
            windowSizeClass = sizeClass,
            displayContext = AppDisplayContext(
                currentWindowWidthDp = widthDp.value.toInt(),
                currentWindowHeightDp = heightDp.value.toInt(),
            ),
            precisePointerConnected = true,
            hardwareKeyboardConnected = true,
        )
    }

    fun destinationForNavKey(key: BiliPaiNavKey): DesktopNavDestination = when (key) {
        is BiliPaiNavKey.MainHost,
        is BiliPaiNavKey.Home,
        is BiliPaiNavKey.Search,
        is BiliPaiNavKey.SearchTrending,
        is BiliPaiNavKey.TopicDetail,
        is BiliPaiNavKey.Partition,
        is BiliPaiNavKey.Category,
        is BiliPaiNavKey.WeeklySeries,
        is BiliPaiNavKey.Subscriptions,
        is BiliPaiNavKey.Bangumi,
        is BiliPaiNavKey.BangumiDetail,
        is BiliPaiNavKey.BangumiReview -> DesktopNavDestination.HOME
        is BiliPaiNavKey.Dynamic,
        is BiliPaiNavKey.DynamicDetail,
        is BiliPaiNavKey.ArticleDetail,
        is BiliPaiNavKey.ArticleCollection -> DesktopNavDestination.DYNAMIC
        is BiliPaiNavKey.ListenVideo,
        is BiliPaiNavKey.AudioMode,
        is BiliPaiNavKey.BgmDetail,
        is BiliPaiNavKey.MusicDetail,
        is BiliPaiNavKey.NativeMusic -> DesktopNavDestination.LISTEN_VIDEO
        is BiliPaiNavKey.LiveList,
        is BiliPaiNavKey.Live,
        is BiliPaiNavKey.LiveSearch,
        is BiliPaiNavKey.LiveArea,
        is BiliPaiNavKey.LiveAreaDetail,
        is BiliPaiNavKey.LiveMatch,
        is BiliPaiNavKey.MatchInfo,
        is BiliPaiNavKey.LiveFollowing -> DesktopNavDestination.LIVE
        is BiliPaiNavKey.DownloadList,
        is BiliPaiNavKey.OfflineVideoPlayer -> DesktopNavDestination.DOWNLOADS
        is BiliPaiNavKey.Favorite,
        is BiliPaiNavKey.FavoritePgc,
        is BiliPaiNavKey.FavoriteSubscribed,
        is BiliPaiNavKey.FavoriteSearch,
        is BiliPaiNavKey.History,
        is BiliPaiNavKey.HistorySearch,
        is BiliPaiNavKey.LikedVideos,
        is BiliPaiNavKey.PersonalRecap,
        is BiliPaiNavKey.PersonalRecapUps,
        is BiliPaiNavKey.SeasonSeriesDetail,
        is BiliPaiNavKey.WatchLater,
        is BiliPaiNavKey.WatchLaterSearch,
        is BiliPaiNavKey.Profile,
        is BiliPaiNavKey.ProfileAccountEdit,
        is BiliPaiNavKey.AccountLedger,
        is BiliPaiNavKey.Following,
        is BiliPaiNavKey.UpowerRank,
        is BiliPaiNavKey.MemberGuard,
        is BiliPaiNavKey.AicuQuery,
        is BiliPaiNavKey.Login,
        is BiliPaiNavKey.Space,
        is BiliPaiNavKey.SpaceWebVideos -> DesktopNavDestination.LIBRARY
        is BiliPaiNavKey.Inbox,
        is BiliPaiNavKey.ReplyMe,
        is BiliPaiNavKey.AtMe,
        is BiliPaiNavKey.LikeMe,
        is BiliPaiNavKey.SystemNotice,
        is BiliPaiNavKey.Chat -> DesktopNavDestination.MESSAGES
        is BiliPaiNavKey.PluginsSettings,
        is BiliPaiNavKey.BuiltinPluginSettings,
        is BiliPaiNavKey.JsonPluginEditor,
        is BiliPaiNavKey.PluginSkinCatalog,
        is BiliPaiNavKey.ContentFilterHistory,
        is BiliPaiNavKey.JsPluginContent,
        is BiliPaiNavKey.ExternalMedia -> DesktopNavDestination.PLUGINS
        is BiliPaiNavKey.Settings,
        is BiliPaiNavKey.SettingsCategory,
        is BiliPaiNavKey.SettingsSearch,
        is BiliPaiNavKey.AppearanceSettings,
        is BiliPaiNavKey.HomeSettings,
        is BiliPaiNavKey.IconSettings,
        is BiliPaiNavKey.AnimationSettings,
        is BiliPaiNavKey.PlaybackSettings,
        is BiliPaiNavKey.PermissionSettings,
        is BiliPaiNavKey.SpacePrivacySettings,
        is BiliPaiNavKey.LoginActivitySettings,
        is BiliPaiNavKey.MessageNotificationSettings,
        is BiliPaiNavKey.CustomPushSettings,
        is BiliPaiNavKey.BottomBarSettings,
        is BiliPaiNavKey.SettingsShare,
        is BiliPaiNavKey.WebDavBackup,
        is BiliPaiNavKey.TipsSettings,
        is BiliPaiNavKey.KeyboardShortcutsSettings,
        is BiliPaiNavKey.GamepadControlSettings,
        is BiliPaiNavKey.OpenSourceLicenses,
        is BiliPaiNavKey.Onboarding,
        is BiliPaiNavKey.ProcessMemory,
        is BiliPaiNavKey.PerformanceHistory -> DesktopNavDestination.SETTINGS
        is BiliPaiNavKey.VideoDetail,
        is BiliPaiNavKey.BangumiPlayer,
        is BiliPaiNavKey.Story -> DesktopNavDestination.PLAYER
        else -> DesktopNavDestination.HOME
    }

    fun sidebarItemForNavKey(
        key: BiliPaiNavKey,
        visibleItems: List<com.android.purebilibili.feature.home.components.BottomNavItem>,
    ): com.android.purebilibili.feature.home.components.BottomNavItem {
        val candidate = when (key) {
            is BiliPaiNavKey.Dynamic,
            is BiliPaiNavKey.DynamicDetail,
            is BiliPaiNavKey.ArticleDetail,
            is BiliPaiNavKey.ArticleCollection -> com.android.purebilibili.feature.home.components.BottomNavItem.DYNAMIC
            is BiliPaiNavKey.History,
            is BiliPaiNavKey.HistorySearch -> com.android.purebilibili.feature.home.components.BottomNavItem.HISTORY
            is BiliPaiNavKey.ListenVideo,
            is BiliPaiNavKey.AudioMode,
            is BiliPaiNavKey.BgmDetail,
            is BiliPaiNavKey.MusicDetail,
            is BiliPaiNavKey.NativeMusic -> com.android.purebilibili.feature.home.components.BottomNavItem.LISTEN_VIDEO
            is BiliPaiNavKey.Favorite,
            is BiliPaiNavKey.FavoriteSearch -> com.android.purebilibili.feature.home.components.BottomNavItem.FAVORITE
            is BiliPaiNavKey.FavoriteSubscribed,
            is BiliPaiNavKey.FavoritePgc -> com.android.purebilibili.feature.home.components.BottomNavItem.FAVORITE_SUBSCRIBED
            is BiliPaiNavKey.WatchLater,
            is BiliPaiNavKey.WatchLaterSearch -> com.android.purebilibili.feature.home.components.BottomNavItem.WATCHLATER
            is BiliPaiNavKey.Subscriptions -> com.android.purebilibili.feature.home.components.BottomNavItem.SUBSCRIPTIONS
            is BiliPaiNavKey.LiveList,
            is BiliPaiNavKey.Live,
            is BiliPaiNavKey.LiveSearch,
            is BiliPaiNavKey.LiveArea,
            is BiliPaiNavKey.LiveAreaDetail,
            is BiliPaiNavKey.LiveMatch,
            is BiliPaiNavKey.MatchInfo,
            is BiliPaiNavKey.LiveFollowing -> com.android.purebilibili.feature.home.components.BottomNavItem.LIVE
            is BiliPaiNavKey.Story -> com.android.purebilibili.feature.home.components.BottomNavItem.STORY
            is BiliPaiNavKey.PluginsSettings,
            is BiliPaiNavKey.BuiltinPluginSettings,
            is BiliPaiNavKey.JsonPluginEditor,
            is BiliPaiNavKey.PluginSkinCatalog,
            is BiliPaiNavKey.ContentFilterHistory,
            is BiliPaiNavKey.JsPluginContent,
            is BiliPaiNavKey.ExternalMedia -> com.android.purebilibili.feature.home.components.BottomNavItem.PLUGINS
            is BiliPaiNavKey.Settings,
            is BiliPaiNavKey.SettingsCategory,
            is BiliPaiNavKey.SettingsSearch,
            is BiliPaiNavKey.AppearanceSettings,
            is BiliPaiNavKey.HomeSettings,
            is BiliPaiNavKey.IconSettings,
            is BiliPaiNavKey.AnimationSettings,
            is BiliPaiNavKey.PlaybackSettings,
            is BiliPaiNavKey.PermissionSettings,
            is BiliPaiNavKey.SpacePrivacySettings,
            is BiliPaiNavKey.LoginActivitySettings,
            is BiliPaiNavKey.MessageNotificationSettings,
            is BiliPaiNavKey.CustomPushSettings,
            is BiliPaiNavKey.BottomBarSettings,
            is BiliPaiNavKey.SettingsShare,
            is BiliPaiNavKey.WebDavBackup,
            is BiliPaiNavKey.TipsSettings,
            is BiliPaiNavKey.KeyboardShortcutsSettings,
            is BiliPaiNavKey.GamepadControlSettings,
            is BiliPaiNavKey.OpenSourceLicenses,
            is BiliPaiNavKey.Onboarding,
            is BiliPaiNavKey.ProcessMemory,
            is BiliPaiNavKey.PerformanceHistory -> com.android.purebilibili.feature.home.components.BottomNavItem.SETTINGS
            is BiliPaiNavKey.Profile,
            is BiliPaiNavKey.ProfileAccountEdit,
            is BiliPaiNavKey.AccountLedger,
            is BiliPaiNavKey.Following,
            is BiliPaiNavKey.UpowerRank,
            is BiliPaiNavKey.MemberGuard,
            is BiliPaiNavKey.AicuQuery,
            is BiliPaiNavKey.Login,
            is BiliPaiNavKey.Space,
            is BiliPaiNavKey.SpaceWebVideos,
            is BiliPaiNavKey.DownloadList,
            is BiliPaiNavKey.OfflineVideoPlayer,
            is BiliPaiNavKey.Inbox,
            is BiliPaiNavKey.ReplyMe,
            is BiliPaiNavKey.AtMe,
            is BiliPaiNavKey.LikeMe,
            is BiliPaiNavKey.SystemNotice,
            is BiliPaiNavKey.Chat,
            is BiliPaiNavKey.LikedVideos,
            is BiliPaiNavKey.PersonalRecap,
            is BiliPaiNavKey.PersonalRecapUps,
            is BiliPaiNavKey.SeasonSeriesDetail -> com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE
            else -> com.android.purebilibili.feature.home.components.BottomNavItem.HOME
        }
        return when {
            candidate in visibleItems -> candidate
            com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE in visibleItems &&
                candidate == com.android.purebilibili.feature.home.components.BottomNavItem.SETTINGS ->
                com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE
            visibleItems.isNotEmpty() -> visibleItems.first()
            else -> com.android.purebilibili.feature.home.components.BottomNavItem.HOME
        }
    }

    fun navKeyForSidebarItem(
        item: com.android.purebilibili.feature.home.components.BottomNavItem,
    ): BiliPaiNavKey = when (item) {
        com.android.purebilibili.feature.home.components.BottomNavItem.HOME -> BiliPaiNavKey.MainHost
        com.android.purebilibili.feature.home.components.BottomNavItem.DYNAMIC -> BiliPaiNavKey.Dynamic
        com.android.purebilibili.feature.home.components.BottomNavItem.STORY -> BiliPaiNavKey.Story()
        com.android.purebilibili.feature.home.components.BottomNavItem.HISTORY -> BiliPaiNavKey.History
        com.android.purebilibili.feature.home.components.BottomNavItem.LISTEN_VIDEO -> BiliPaiNavKey.ListenVideo
        com.android.purebilibili.feature.home.components.BottomNavItem.PROFILE -> BiliPaiNavKey.Profile
        com.android.purebilibili.feature.home.components.BottomNavItem.FAVORITE -> BiliPaiNavKey.Favorite
        com.android.purebilibili.feature.home.components.BottomNavItem.FAVORITE_SUBSCRIBED -> BiliPaiNavKey.FavoriteSubscribed
        com.android.purebilibili.feature.home.components.BottomNavItem.SUBSCRIPTIONS -> BiliPaiNavKey.Subscriptions
        com.android.purebilibili.feature.home.components.BottomNavItem.LIVE -> BiliPaiNavKey.LiveList
        com.android.purebilibili.feature.home.components.BottomNavItem.WATCHLATER -> BiliPaiNavKey.WatchLater
        com.android.purebilibili.feature.home.components.BottomNavItem.SETTINGS -> BiliPaiNavKey.Settings
        com.android.purebilibili.feature.home.components.BottomNavItem.PLUGINS -> BiliPaiNavKey.PluginsSettings()
    }
}
