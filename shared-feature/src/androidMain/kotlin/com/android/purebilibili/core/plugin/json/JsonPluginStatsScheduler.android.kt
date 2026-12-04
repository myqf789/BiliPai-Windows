package com.android.purebilibili.core.plugin.json

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

actual fun scheduleJsonPluginStatsSummary(
    context: PlatformContext,
    enabled: Boolean,
) {
    val appCtx = context.appScopeContext()
    JsonPluginStatsNotificationHooks.onScheduleSummary?.let { hook ->
        hook(appCtx, enabled)
        return
    }
    // Fallback reflection into :app WorkManager helper when Worker class has not initialized hooks yet.
    runCatching {
        val helper = Class.forName("com.android.purebilibili.core.plugin.json.JsonPluginStatsSummaryWorkerKt")
        val method = helper.getDeclaredMethod(
            "scheduleJsonPluginStatsSummaryWorker",
            android.content.Context::class.java,
            Boolean::class.javaPrimitiveType,
        )
        method.invoke(null, appCtx, enabled)
    }
}

actual fun postJsonPluginStatsTestNotification(
    context: PlatformContext,
): Boolean {
    val appCtx = context.appScopeContext()
    JsonPluginStatsNotificationHooks.onPostTestNotification?.let { hook ->
        return hook(appCtx)
    }
    return runCatching {
        val helper = Class.forName("com.android.purebilibili.core.plugin.json.JsonPluginStatsSummaryWorkerKt")
        val method = helper.getDeclaredMethod(
            "postJsonPluginStatsTestNotificationWorker",
            android.content.Context::class.java,
        )
        method.invoke(null, appCtx) as? Boolean ?: false
    }.getOrDefault(false)
}
