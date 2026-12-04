package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

actual fun scheduleSponsorBlockDailySummary(
    context: PlatformContext,
    enabled: Boolean,
) {
    val appCtx = context.appScopeContext()
    SponsorBlockNotificationHooks.onScheduleSummary?.let { hook ->
        hook(appCtx, enabled)
        return
    }
    runCatching {
        val helper = Class.forName("com.android.purebilibili.feature.plugin.SponsorBlockDailySummaryWorkerKt")
        val method = helper.getDeclaredMethod(
            "scheduleSponsorBlockDailySummaryWorker",
            android.content.Context::class.java,
            Boolean::class.javaPrimitiveType,
        )
        method.invoke(null, appCtx, enabled)
    }
}

actual fun postSponsorBlockTestNotification(
    context: PlatformContext,
    config: SponsorBlockConfig,
): Boolean {
    val appCtx = context.appScopeContext()
    SponsorBlockNotificationHooks.onPostTestNotification?.let { hook ->
        return hook(appCtx, config)
    }
    return runCatching {
        val helper = Class.forName("com.android.purebilibili.feature.plugin.SponsorBlockDailySummaryWorkerKt")
        val method = helper.getDeclaredMethod(
            "postSponsorBlockTestNotificationWorker",
            android.content.Context::class.java,
            SponsorBlockConfig::class.java,
        )
        method.invoke(null, appCtx, config) as? Boolean ?: false
    }.getOrDefault(false)
}
