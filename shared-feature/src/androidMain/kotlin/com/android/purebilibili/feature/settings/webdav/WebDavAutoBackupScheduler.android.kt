package com.android.purebilibili.feature.settings.webdav

import android.content.Context
import com.android.purebilibili.core.platform.PlatformContext

actual object WebDavAutoBackupScheduler {
    actual fun sync(context: PlatformContext, config: WebDavBackupConfig) {
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.settings.webdav.WebDavAutoBackupWorkerSchedulerBridge")
            clazz.getMethod("sync", Context::class.java, WebDavBackupConfig::class.java)
                .invoke(null, context.applicationContext, config)
        }
    }

    actual fun cancel(context: PlatformContext) {
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.settings.webdav.WebDavAutoBackupWorkerSchedulerBridge")
            clazz.getMethod("cancel", Context::class.java)
                .invoke(null, context.applicationContext)
        }
    }
}
