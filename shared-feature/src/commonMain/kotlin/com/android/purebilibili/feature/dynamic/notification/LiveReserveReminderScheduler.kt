package com.android.purebilibili.feature.dynamic.notification

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.dynamic.components.DynamicReserveAction

expect object LiveReserveReminderScheduler {
    suspend fun schedule(context: PlatformContext, action: DynamicReserveAction)
    suspend fun cancel(context: PlatformContext, reserveId: Long)
    fun notificationTag(reserveId: Long): String
    fun notificationId(reserveId: Long): Int
}
