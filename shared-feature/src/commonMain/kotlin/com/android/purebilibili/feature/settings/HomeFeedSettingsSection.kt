package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.home.DynamicSettingsStore
import com.android.purebilibili.feature.dynamic.defaultDynamicTabVisibleIds
import com.android.purebilibili.feature.dynamic.resolveDynamicVisibleTabIdsAfterToggle
import kotlinx.coroutines.launch

@Composable
internal fun HomeFeedSettingsSection() {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val feedSources by SettingsManager.getFeedSources(context).collectAsStateWithLifecycle(
        initialValue = androidx.compose.runtime.remember(context) { SettingsManager.getFeedSourcesSync(context) }
    )
    val incrementalTimelineRefreshEnabled by SettingsManager.getIncrementalTimelineRefresh(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val dynamicVisibleTabIds by SettingsManager.getDynamicTabVisibleTabs(context)
        .collectAsStateWithLifecycle(initialValue = defaultDynamicTabVisibleIds)
    val dynamicTabOrder by SettingsManager.getDynamicTabOrder(context)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dynamicImagePreviewTextVisible by SettingsManager.getDynamicImagePreviewTextVisible(context)
        .collectAsStateWithLifecycle(initialValue = true)
    val dynamicCommentPreviewVisible by DynamicSettingsStore.observeCommentPreviewVisible(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val dynamicDetailImageLayout by SettingsManager.getDynamicDetailImageLayout(context)
        .collectAsStateWithLifecycle(initialValue = SettingsManager.peekDynamicDetailImageLayout(context))
    val dynamicTopBarCollapseOnScroll by SettingsManager
        .getDynamicTopBarCollapseOnScroll(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val dynamicFeedLayoutMode by SettingsManager
        .getDynamicFeedLayoutMode(context)
        .collectAsStateWithLifecycle(initialValue = SettingsManager.DynamicFeedLayoutMode.WATERFALL)

    FeedApiSection(
        feedSources = feedSources,
        incrementalTimelineRefreshEnabled = incrementalTimelineRefreshEnabled,
        dynamicImagePreviewTextVisible = dynamicImagePreviewTextVisible,
        dynamicCommentPreviewVisible = dynamicCommentPreviewVisible,
        dynamicDetailImageLayout = dynamicDetailImageLayout,
        dynamicTopBarCollapseOnScroll = dynamicTopBarCollapseOnScroll,
        dynamicFeedLayoutMode = dynamicFeedLayoutMode,
        dynamicVisibleTabIds = dynamicVisibleTabIds,
        dynamicTabOrder = dynamicTabOrder,
        onFeedSourcesChange = { sources ->
            scope.launch {
                SettingsManager.setFeedSources(context, sources)
                PlatformToastBridge.show(
                    context,
                    featureString(
                        "settings_feed_api_changed",
                        localizedFeedSourcesSummary(context, sources),
                        context = context,
                    ),
                )
            }
        },
        onIncrementalTimelineRefreshChange = { value -> scope.launch { SettingsManager.setIncrementalTimelineRefresh(context, value) } },
        onDynamicImagePreviewTextVisibleChange = { value -> scope.launch { SettingsManager.setDynamicImagePreviewTextVisible(context, value) } },
        onDynamicCommentPreviewVisibleChange = { value -> scope.launch { DynamicSettingsStore.setCommentPreviewVisible(context, value) } },
        onDynamicDetailImageLayoutChange = { value -> scope.launch { SettingsManager.setDynamicDetailImageLayout(context, value) } },
        onDynamicTopBarCollapseOnScrollChange = { value -> scope.launch { SettingsManager.setDynamicTopBarCollapseOnScroll(context, value) } },
        onDynamicFeedLayoutModeChange = { value -> scope.launch { SettingsManager.setDynamicFeedLayoutMode(context, value) } },
        onDynamicTabOrderChange = { value -> scope.launch { SettingsManager.setDynamicTabOrder(context, value) } },
        onDynamicTabVisibilityChange = { tabId ->
            scope.launch { SettingsManager.setDynamicTabVisibleTabs(context, resolveDynamicVisibleTabIdsAfterToggle(dynamicVisibleTabIds, tabId)) }
        },
    )
}

@Composable
internal fun DynamicUpListVisibilityPreference() {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val visible by DynamicSettingsStore.observeUpListVisible(context).collectAsStateWithLifecycle(initialValue = true)
    SettingsItemAnchor("home.dynamic_up_list_visible") {
        com.android.purebilibili.core.ui.components.AppSwitchPreference(
            title = settingItemTitle("home.dynamic_up_list_visible"),
            subtitle = "显示动态页顶部横向头像栏；关闭后仍可浏览全部动态",
            icon = rememberSettingsSemanticIcon(SettingsIconRole.DYNAMIC_UP_LIST),
            checked = visible,
            onCheckedChange = { value -> scope.launch { DynamicSettingsStore.setUpListVisible(context, value) } },
        )
    }
}
