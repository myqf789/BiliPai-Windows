package com.android.purebilibili.feature.dynamic.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import com.android.purebilibili.EXTRA_PENDING_NAVIGATION_ROUTE
import com.android.purebilibili.MainActivity
import com.android.purebilibili.app.LIVE_RESERVE_NOTIFICATION_CHANNEL_ID
import com.android.purebilibili.core.notification.liveupdate.LiveUpdateActionReceiver
import com.android.purebilibili.core.notification.liveupdate.LiveUpdateLiveReserveState
import com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory
import com.android.purebilibili.core.notification.liveupdate.resolveLiveUpdateLiveReserveTimeoutMs
import com.android.purebilibili.feature.dynamic.components.resolveLiveReserveNotificationTime
import com.android.purebilibili.navigation.ScreenRoutes
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Keep
object LiveReserveReminderWorkerBridge {
    private const val REMINDER_LEAD_MILLIS = 10 * 60 * 1000L
    private val notificationMutex = Mutex()

    @Keep
    @JvmStatic
    fun scheduleBlocking(
        context: Context,
        reserveId: Long,
        dynamicId: String,
        title: String,
        startAtMillis: Long,
    ) = runBlocking {
        if (reserveId <= 0L) return@runBlocking
        if (dynamicId.isBlank()) {
            cancel(context, reserveId)
            return@runBlocking
        }
        val now = System.currentTimeMillis()
        val reminderAtMillis = startAtMillis - REMINDER_LEAD_MILLIS
        if (startAtMillis <= now) {
            cancel(context, reserveId)
            return@runBlocking
        }
        val work = OneTimeWorkRequestBuilder<LiveReserveReminderWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(LiveReserveReminderWorker.KEY_RESERVE_ID, reserveId)
                    .putString(LiveReserveReminderWorker.KEY_DYNAMIC_ID, dynamicId)
                    .putString(LiveReserveReminderWorker.KEY_TITLE, title)
                    .putLong(LiveReserveReminderWorker.KEY_START_AT, startAtMillis)
                    .build(),
            )
            .setInitialDelay((reminderAtMillis - now).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .addTag(workName(reserveId))
            .build()
        val appContext = context.applicationContext
        notificationMutex.withLock {
            withContext(NonCancellable) {
                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    workName(reserveId),
                    ExistingWorkPolicy.REPLACE,
                    work,
                ).await()
                cancelNotification(appContext, reserveId)
            }
        }
    }

    @Keep
    @JvmStatic
    fun cancelBlocking(context: Context, reserveId: Long) = runBlocking {
        cancel(context, reserveId)
    }

    private suspend fun cancel(context: Context, reserveId: Long) {
        if (reserveId <= 0L) return
        val appContext = context.applicationContext
        notificationMutex.withLock {
            withContext(NonCancellable) {
                WorkManager.getInstance(appContext).cancelUniqueWork(workName(reserveId)).await()
                cancelNotification(appContext, reserveId)
            }
        }
    }

    internal suspend fun publishIfCurrent(context: Context, workId: UUID, publish: () -> Unit) {
        notificationMutex.withLock {
            val workInfo = WorkManager.getInstance(context).getWorkInfoByIdFlow(workId).first()
            if (workInfo?.state == WorkInfo.State.RUNNING) publish()
        }
    }

    private fun cancelNotification(context: Context, reserveId: Long) {
        NotificationManagerCompat.from(context).cancel(
            LiveReserveReminderScheduler.notificationTag(reserveId),
            LiveReserveReminderScheduler.notificationId(reserveId),
        )
    }

    private fun workName(reserveId: Long) = "live_reserve_reminder_$reserveId"
}

internal class LiveReserveReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val reserveId = inputData.getLong(KEY_RESERVE_ID, 0L)
        val dynamicId = inputData.getString(KEY_DYNAMIC_ID).orEmpty()
        val title = inputData.getString(KEY_TITLE).orEmpty()
        val startAtMillis = inputData.getLong(KEY_START_AT, 0L)
        if (reserveId <= 0L || dynamicId.isBlank() || startAtMillis <= 0L) return Result.failure()
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            return Result.success()
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(LIVE_RESERVE_NOTIFICATION_CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE
        ) return Result.success()

        val notificationId = LiveReserveReminderScheduler.notificationId(reserveId)
        val route = ScreenRoutes.DynamicDetail.createRoute(dynamicId)
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            Intent(applicationContext, MainActivity::class.java).apply {
                data = Uri.Builder()
                    .scheme("bilipai-notification")
                    .authority("live-reserve")
                    .appendPath(reserveId.toString())
                    .build()
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_PENDING_NAVIGATION_ROUTE, route)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val formattedTime = resolveLiveReserveNotificationTime(startAtMillis)
        val notificationTag = LiveReserveReminderScheduler.notificationTag(reserveId)
        return try {
            LiveReserveReminderWorkerBridge.publishIfCurrent(applicationContext, id) {
                val timeoutMs = resolveLiveUpdateLiveReserveTimeoutMs(startAtMillis, System.currentTimeMillis())
                    ?: return@publishIfCurrent
                val notification = LiveUpdateNotificationFactory.buildLiveReserveNotification(
                    context = applicationContext,
                    state = LiveUpdateLiveReserveState(title, startAtMillis, timeoutMs),
                    formattedTime = formattedTime,
                    contentIntent = contentIntent,
                    dismissIntent = LiveUpdateActionReceiver.createDismissLiveReservePendingIntent(
                        context = applicationContext,
                        notificationTag = notificationTag,
                        notificationId = notificationId,
                    ),
                )
                NotificationManagerCompat.from(applicationContext).notify(notificationTag, notificationId, notification)
            }
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }

    companion object {
        const val KEY_RESERVE_ID = "reserve_id"
        const val KEY_DYNAMIC_ID = "dynamic_id"
        const val KEY_TITLE = "title"
        const val KEY_START_AT = "start_at"
    }
}
