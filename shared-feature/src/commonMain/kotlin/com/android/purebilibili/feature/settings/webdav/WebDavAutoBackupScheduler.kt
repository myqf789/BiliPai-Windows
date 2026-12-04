package com.android.purebilibili.feature.settings.webdav

import com.android.purebilibili.core.platform.PlatformContext

expect object WebDavAutoBackupScheduler {
    fun sync(context: PlatformContext, config: WebDavBackupConfig)
    fun cancel(context: PlatformContext)
}
