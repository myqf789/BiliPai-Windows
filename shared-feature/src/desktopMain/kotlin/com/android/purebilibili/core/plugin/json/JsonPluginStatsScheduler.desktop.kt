package com.android.purebilibili.core.plugin.json

import com.android.purebilibili.core.platform.BackgroundTaskHandler
import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import com.android.purebilibili.core.platform.appScopeContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val JSON_PLUGIN_STATS_SUMMARY_TASK_ID = "json_plugin_stats_summary_daily"
private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

private val schedulerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

internal fun registerJsonPluginStatsDesktopTaskHandler(context: PlatformContext) {
    val appCtx = context.appScopeContext()
    val scheduler = SharedTaskSchedulerBridge.default(appCtx)
    scheduler.registerHandler(
        JSON_PLUGIN_STATS_SUMMARY_TAG,
        BackgroundTaskHandler {
            runCatching {
                JsonPluginManager.initialize(appCtx)
                val config = readJsonPluginStatsNotificationConfig(appCtx)
                val notification = buildJsonPluginStatsSummaryNotification(
                    config = config,
                    plugins = JsonPluginManager.plugins.value,
                    currentStats = JsonPluginManager.filterStats.value,
                    lastSummaryStats = readLastJsonPluginStatsSummary(appCtx),
                ) ?: return@runCatching
                val posted = PushNotificationBridge.post(
                    appCtx,
                    PushNotificationPayload(
                        id = JSON_PLUGIN_STATS_SUMMARY_TASK_ID,
                        title = notification.title,
                        body = notification.body,
                        channelId = "json_plugin_stats",
                        deepLinkRoute = "bilipai://plugins",
                    ),
                )
                if (posted) {
                    persistLastJsonPluginStatsSummary(appCtx, notification.nextSummaryStats)
                }
            }
            Result.success(Unit)
        },
    )
}

actual fun scheduleJsonPluginStatsSummary(
    context: PlatformContext,
    enabled: Boolean,
) {
    val appCtx = context.appScopeContext()
    registerJsonPluginStatsDesktopTaskHandler(appCtx)
    val scheduler = SharedTaskSchedulerBridge.default(appCtx)
    schedulerScope.launch {
        if (!enabled) {
            scheduler.cancel(JSON_PLUGIN_STATS_SUMMARY_TASK_ID)
        } else {
            scheduler.enqueue(
                BackgroundTaskRequest(
                    id = JSON_PLUGIN_STATS_SUMMARY_TASK_ID,
                    tag = JSON_PLUGIN_STATS_SUMMARY_TAG,
                    intervalMs = ONE_DAY_MS,
                    initialDelayMs = ONE_DAY_MS,
                ),
            )
        }
    }
}

actual fun postJsonPluginStatsTestNotification(
    context: PlatformContext,
): Boolean {
    val appCtx = context.appScopeContext()
    val content = buildJsonPluginStatsTestNotification()
    return PushNotificationBridge.post(
        appCtx,
        PushNotificationPayload(
            id = "json_plugin_stats_test",
            title = content.title,
            body = content.body,
            channelId = "json_plugin_stats",
            deepLinkRoute = "bilipai://plugins",
        ),
    )
}
