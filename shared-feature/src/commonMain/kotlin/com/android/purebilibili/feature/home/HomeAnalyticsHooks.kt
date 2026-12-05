package com.android.purebilibili.feature.home

import com.android.purebilibili.core.bridge.AnalyticsTelemetryHooks
import kotlin.concurrent.Volatile

/**
 * Decouples `:shared-feature`'s home telemetry from `:app`'s `AnalyticsHelper`.
 */
object HomeAnalyticsHooks {
    @Volatile
    var logCategoryView: (categoryName: String, categoryId: Int?) -> Unit = { categoryName, _ ->
        AnalyticsTelemetryHooks.logScreenView("HomeCategory:$categoryName", null)
    }

    @Volatile
    var logHomeReturnAnimationPerformance: (
        actualDurationMs: Long,
        plannedSuppressionMs: Long,
        sharedTransitionEnabled: Boolean,
        sharedTransitionReady: Boolean,
        isQuickReturn: Boolean,
        isTabletLayout: Boolean,
        cardAnimationEnabled: Boolean,
        builtinPluginEnabledCount: Int,
        playerPluginEnabledCount: Int,
        feedPluginEnabledCount: Int,
        danmakuPluginEnabledCount: Int,
        jsonPluginEnabledCount: Int,
        jsonFeedPluginEnabledCount: Int,
        jsonDanmakuPluginEnabledCount: Int,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
}
