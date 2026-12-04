package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.BackgroundTaskHandler
import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private const val SPONSOR_BLOCK_DAILY_TASK_ID = "sponsor_block_daily_summary"
private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

private val sponsorBlockSchedulerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

internal fun registerSponsorBlockDesktopTaskHandler(context: PlatformContext) {
    val appCtx = context.appScopeContext()
    val scheduler = SharedTaskSchedulerBridge.default(appCtx)
    scheduler.registerHandler(
        SPONSOR_BLOCK_DAILY_SUMMARY_TAG,
        BackgroundTaskHandler {
            runCatching {
                val raw = PluginStore.getConfigJson(appCtx, BuiltinPluginIds.SPONSOR_BLOCK)
                val config = if (raw.isNullOrBlank()) {
                    SponsorBlockConfig.default()
                } else {
                    Json.decodeFromString<SponsorBlockConfig>(raw).normalized()
                }
                val records = SponsorBlockInsightStore.readRecords(appCtx)
                val notification = buildSponsorBlockDailySummaryNotification(
                    config = config,
                    records = records,
                    dayStartMs = currentLocalDayStartMs(),
                ) ?: return@runCatching
                PushNotificationBridge.post(
                    appCtx,
                    PushNotificationPayload(
                        id = SPONSOR_BLOCK_DAILY_TASK_ID,
                        title = notification.title,
                        body = notification.body,
                        channelId = "sponsor_block",
                        deepLinkRoute = "bilipai://plugins",
                    ),
                )
            }
            Result.success(Unit)
        },
    )
}

actual fun scheduleSponsorBlockDailySummary(
    context: PlatformContext,
    enabled: Boolean,
) {
    val appCtx = context.appScopeContext()
    registerSponsorBlockDesktopTaskHandler(appCtx)
    val scheduler = SharedTaskSchedulerBridge.default(appCtx)
    sponsorBlockSchedulerScope.launch {
        if (!enabled) {
            scheduler.cancel(SPONSOR_BLOCK_DAILY_TASK_ID)
        } else {
            scheduler.enqueue(
                BackgroundTaskRequest(
                    id = SPONSOR_BLOCK_DAILY_TASK_ID,
                    tag = SPONSOR_BLOCK_DAILY_SUMMARY_TAG,
                    intervalMs = ONE_DAY_MS,
                    initialDelayMs = ONE_DAY_MS,
                ),
            )
        }
    }
}

actual fun postSponsorBlockTestNotification(
    context: PlatformContext,
    config: SponsorBlockConfig,
): Boolean {
    val appCtx = context.appScopeContext()
    val content = buildSponsorBlockTestNotification(config)
    return PushNotificationBridge.post(
        appCtx,
        PushNotificationPayload(
            id = "sponsor_block_test",
            title = content.title,
            body = content.body,
            channelId = "sponsor_block",
            deepLinkRoute = "bilipai://plugins",
        ),
    )
}
