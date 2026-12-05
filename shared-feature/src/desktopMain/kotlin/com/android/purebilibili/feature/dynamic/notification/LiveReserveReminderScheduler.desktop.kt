package com.android.purebilibili.feature.dynamic.notification

import com.android.purebilibili.core.platform.BackgroundTaskHandler
import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import com.android.purebilibili.core.platform.PushNotificationPayload
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.feature.dynamic.components.DynamicReserveAction
import com.android.purebilibili.feature.dynamic.components.resolveLiveReserveNotificationTime
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val LIVE_RESERVE_REMINDER_LEAD_MILLIS = 10 * 60 * 1000L
private const val LIVE_RESERVE_TASK_TAG = "live_reserve_reminder"

actual object LiveReserveReminderScheduler {
    private val reminderMutex = Mutex()
    private val pendingReminders = mutableMapOf<Long, DynamicReserveAction>()

    actual suspend fun schedule(context: PlatformContext, action: DynamicReserveAction) {
        if (action.reserveId <= 0L) return
        val startAtMillis = action.startAtMillis
        if (action.dynamicId.isBlank() || startAtMillis == null) {
            cancel(context, action.reserveId)
            return
        }
        val now = currentEpochMillis()
        if (startAtMillis <= now) {
            cancel(context, action.reserveId)
            return
        }
        val appCtx = context.appScopeContext()
        val scheduler = SharedTaskSchedulerBridge.default(appCtx)
        scheduler.registerHandler(
            LIVE_RESERVE_TASK_TAG,
            BackgroundTaskHandler {
                val snapshot = reminderMutex.withLock { pendingReminders.values.toList() }
                val triggerNow = currentEpochMillis()
                snapshot.forEach { item ->
                    val itemStart = item.startAtMillis ?: return@forEach
                    if (triggerNow >= itemStart - LIVE_RESERVE_REMINDER_LEAD_MILLIS && triggerNow <= itemStart + 5 * 60 * 1000L) {
                        val formattedTime = resolveLiveReserveNotificationTime(itemStart)
                        PushNotificationBridge.post(
                            appCtx,
                            PushNotificationPayload(
                                id = notificationTag(item.reserveId),
                                title = "直播预约即将开播",
                                body = "${item.title.ifBlank { "预约直播" }}（$formattedTime）",
                                channelId = "live_reserve",
                                deepLinkRoute = "bilipai://dynamic/${item.dynamicId}",
                            ),
                        )
                        reminderMutex.withLock { pendingReminders.remove(item.reserveId) }
                    }
                }
                Result.success(Unit)
            },
        )
        val delayMs = (startAtMillis - LIVE_RESERVE_REMINDER_LEAD_MILLIS - now).coerceAtLeast(0L)
        reminderMutex.withLock {
            pendingReminders[action.reserveId] = action
            scheduler.enqueue(
                BackgroundTaskRequest(
                    id = workName(action.reserveId),
                    tag = LIVE_RESERVE_TASK_TAG,
                    initialDelayMs = delayMs,
                ),
            )
        }
    }

    actual suspend fun cancel(context: PlatformContext, reserveId: Long) {
        if (reserveId <= 0L) return
        val appCtx = context.appScopeContext()
        val scheduler = SharedTaskSchedulerBridge.default(appCtx)
        reminderMutex.withLock {
            pendingReminders.remove(reserveId)
            scheduler.cancel(workName(reserveId))
        }
    }

    actual fun notificationTag(reserveId: Long): String = "live-reserve:$reserveId"

    actual fun notificationId(reserveId: Long): Int =
        (reserveId % Int.MAX_VALUE).toInt().coerceAtLeast(1)

    private fun workName(reserveId: Long) = "live_reserve_reminder_$reserveId"
}
