package com.android.purebilibili.feature.dynamic.notification

import android.content.Context
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.dynamic.components.DynamicReserveAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual object LiveReserveReminderScheduler {
    actual suspend fun schedule(context: PlatformContext, action: DynamicReserveAction) {
        if (action.reserveId <= 0L) return
        val startAtMillis = action.startAtMillis
        if (action.dynamicId.isBlank() || startAtMillis == null) {
            cancel(context, action.reserveId)
            return
        }
        withContext(Dispatchers.IO) {
            runCatching {
                val clazz = Class.forName(
                    "com.android.purebilibili.feature.dynamic.notification.LiveReserveReminderWorkerBridge",
                )
                val method = clazz.getDeclaredMethod(
                    "scheduleBlocking",
                    Context::class.java,
                    Long::class.javaPrimitiveType,
                    String::class.java,
                    String::class.java,
                    Long::class.javaPrimitiveType,
                )
                method.invoke(
                    null,
                    context.applicationContext,
                    action.reserveId,
                    action.dynamicId,
                    action.title,
                    startAtMillis,
                )
            }
        }
    }

    actual suspend fun cancel(context: PlatformContext, reserveId: Long) {
        if (reserveId <= 0L) return
        withContext(Dispatchers.IO) {
            runCatching {
                val clazz = Class.forName(
                    "com.android.purebilibili.feature.dynamic.notification.LiveReserveReminderWorkerBridge",
                )
                val method = clazz.getDeclaredMethod(
                    "cancelBlocking",
                    Context::class.java,
                    Long::class.javaPrimitiveType,
                )
                method.invoke(null, context.applicationContext, reserveId)
            }
        }
    }

    actual fun notificationTag(reserveId: Long): String = "live-reserve:$reserveId"

    actual fun notificationId(reserveId: Long): Int =
        (reserveId % Int.MAX_VALUE).toInt().coerceAtLeast(1)
}
