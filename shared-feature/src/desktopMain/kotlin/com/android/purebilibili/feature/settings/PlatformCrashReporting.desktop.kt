package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.edit

actual fun setPlatformCrashReportingEnabled(enabled: Boolean) {
    AppRuntimeContext.getOrNull()?.let { ctx ->
        KeyValueStoreFactory.open(ctx, "crash_tracking").edit {
            putBoolean("enabled", enabled)
        }
    }
}
