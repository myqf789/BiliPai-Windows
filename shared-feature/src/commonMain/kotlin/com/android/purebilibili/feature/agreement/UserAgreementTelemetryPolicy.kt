package com.android.purebilibili.feature.agreement

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.DEFAULT_ANALYTICS_ENABLED
import com.android.purebilibili.core.store.DEFAULT_CRASH_TRACKING_ENABLED

data class UserAgreementTelemetryChoice(
    val crashTrackingEnabled: Boolean,
    val analyticsEnabled: Boolean,
)

internal fun resolveInitialUserAgreementTelemetryChoice(
    storedCrashTracking: Boolean?,
    storedAnalytics: Boolean?,
    defaultCrashTracking: Boolean = DEFAULT_CRASH_TRACKING_ENABLED,
    defaultAnalytics: Boolean = DEFAULT_ANALYTICS_ENABLED,
): UserAgreementTelemetryChoice = UserAgreementTelemetryChoice(
    crashTrackingEnabled = storedCrashTracking ?: defaultCrashTracking,
    analyticsEnabled = storedAnalytics ?: defaultAnalytics,
)

fun shouldEnableStartupTelemetry(
    agreementAccepted: Boolean,
    preferenceEnabled: Boolean,
): Boolean = agreementAccepted && preferenceEnabled

internal fun readInitialUserAgreementTelemetryChoice(
    context: PlatformContext,
): UserAgreementTelemetryChoice {
    val crashPrefs = KeyValueStoreFactory.open(context, "crash_tracking")
    val analyticsPrefs = KeyValueStoreFactory.open(context, "analytics_tracking")
    return resolveInitialUserAgreementTelemetryChoice(
        storedCrashTracking = if (crashPrefs.contains("enabled")) {
            crashPrefs.getBoolean("enabled", DEFAULT_CRASH_TRACKING_ENABLED)
        } else {
            null
        },
        storedAnalytics = if (analyticsPrefs.contains("enabled")) {
            analyticsPrefs.getBoolean("enabled", DEFAULT_ANALYTICS_ENABLED)
        } else {
            null
        },
    )
}
