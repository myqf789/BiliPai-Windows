package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.PlatformContext
import kotlin.concurrent.Volatile

const val SPONSOR_BLOCK_DAILY_SUMMARY_TAG = "sponsor_block_daily_summary"

object SponsorBlockNotificationHooks {
    @Volatile
    var onScheduleSummary: ((PlatformContext, Boolean) -> Unit)? = null

    @Volatile
    var onPostTestNotification: ((PlatformContext, SponsorBlockConfig) -> Boolean)? = null
}

expect fun scheduleSponsorBlockDailySummary(
    context: PlatformContext,
    enabled: Boolean,
)

expect fun postSponsorBlockTestNotification(
    context: PlatformContext,
    config: SponsorBlockConfig,
): Boolean
