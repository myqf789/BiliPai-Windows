package com.android.purebilibili.feature.home.components

import com.android.purebilibili.navigation.ScreenRoutes

/**
 * 底部导航项枚举。图标与本地化资源由各端主题/导航适配器解析。
 */
enum class BottomNavItem(
    val label: String,
    val legacyAliases: List<String> = emptyList(),
    val route: String,
) {
    HOME(
        label = "推荐",
        legacyAliases = emptyList(),
        route = ScreenRoutes.Home.route,
    ),
    DYNAMIC(
        label = "动态",
        legacyAliases = emptyList(),
        route = ScreenRoutes.Dynamic.route,
    ),
    STORY(
        label = "刷视频",
        legacyAliases = emptyList(),
        route = ScreenRoutes.Story.baseRoute,
    ),
    HISTORY(
        label = "历史",
        legacyAliases = listOf("历史记录"),
        route = ScreenRoutes.History.route,
    ),
    LISTEN_VIDEO(
        label = "听视频",
        legacyAliases = listOf("音乐"),
        route = ScreenRoutes.ListenVideo.route,
    ),
    PROFILE(
        label = "我的",
        legacyAliases = listOf("个人中心"),
        route = ScreenRoutes.Profile.route,
    ),
    FAVORITE(
        label = "收藏",
        legacyAliases = listOf("收藏夹"),
        route = ScreenRoutes.Favorite.route,
    ),
    FAVORITE_SUBSCRIBED(
        label = "合集订阅",
        legacyAliases = listOf("订阅合集", "订阅收藏夹"),
        route = ScreenRoutes.FavoriteSubscribed.route,
    ),
    SUBSCRIPTIONS(
        label = "订阅",
        legacyAliases = listOf("订阅源", "RSS"),
        route = ScreenRoutes.Subscriptions.route,
    ),
    LIVE(
        label = "直播",
        legacyAliases = emptyList(),
        route = ScreenRoutes.LiveList.route,
    ),
    WATCHLATER(
        label = "稍后看",
        legacyAliases = listOf("稍后再看"),
        route = ScreenRoutes.WatchLater.route,
    ),
    SETTINGS(
        label = "设置",
        legacyAliases = emptyList(),
        route = ScreenRoutes.Settings.route,
    ),
    PLUGINS(
        label = "插件",
        legacyAliases = listOf("插件中心"),
        route = ScreenRoutes.PluginsSettings.createRoute(),
    ),
}

fun resolveBottomNavItemLookupKeys(item: BottomNavItem): Set<String> {
    return linkedSetOf(
        item.name,
        item.name.lowercase(),
        item.name.uppercase(),
        item.route,
        item.route.lowercase(),
        item.route.uppercase(),
        item.label,
        item.label.lowercase(),
        *item.legacyAliases.toTypedArray(),
    )
}
