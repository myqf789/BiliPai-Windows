package com.android.purebilibili.feature.settings.webdav

import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import kotlinx.coroutines.runBlocking

actual object WebDavAutoBackupScheduler {
    const val WORK_ID = "webdav_auto_backup"
    const val TASK_TAG = "webdav_auto_backup"

    actual fun sync(context: PlatformContext, config: WebDavBackupConfig) {
        if (!shouldScheduleWebDavAutoBackup(config)) {
            cancel(context)
            return
        }
        val scheduler = SharedTaskSchedulerBridge.default(context)
        runBlocking {
            scheduler.enqueueUniquePeriodic(
                BackgroundTaskRequest(
                    id = WORK_ID,
                    tag = TASK_TAG,
                    intervalMs = WEBDAV_AUTO_BACKUP_INTERVAL_HOURS * 60L * 60L * 1000L,
                    initialDelayMs = WEBDAV_AUTO_BACKUP_FLEX_HOURS * 60L * 60L * 1000L,
                )
            )
        }
    }

    actual fun cancel(context: PlatformContext) {
        val scheduler = SharedTaskSchedulerBridge.default(context)
        runBlocking {
            scheduler.cancelById(WORK_ID)
        }
    }
}
