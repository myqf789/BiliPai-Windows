package com.android.purebilibili.core.plugin.json

import com.android.purebilibili.core.platform.PlatformContext

const val JSON_PLUGIN_STATS_SUMMARY_TAG = "json_plugin_stats_summary"

/** Platform hook for Android WorkManager/NotificationCompat; Desktop uses SharedTaskSchedulerBridge directly. */
object JsonPluginStatsNotificationHooks {
    @Volatile
    var onScheduleSummary: ((PlatformContext, Boolean) -> Unit)? = null

    @Volatile
    var onPostTestNotification: ((PlatformContext) -> Boolean)? = null
}

expect fun scheduleJsonPluginStatsSummary(
    context: PlatformContext,
    enabled: Boolean,
)

expect fun postJsonPluginStatsTestNotification(
    context: PlatformContext,
): Boolean
