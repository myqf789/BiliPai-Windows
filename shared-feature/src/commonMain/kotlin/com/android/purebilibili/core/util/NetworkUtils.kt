package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.VideoQuality

expect object NetworkUtils {
    fun isNetworkAvailable(context: PlatformContext): Boolean
    fun isWifi(context: PlatformContext): Boolean
    fun isMobileData(context: PlatformContext): Boolean
    fun getDefaultQualityId(context: PlatformContext, isOnWifi: Boolean = isWifi(context)): Int
    fun getPlayableDefaultQualityId(
        context: PlatformContext,
        isLoggedIn: Boolean,
        isVip: Boolean,
    ): Int
    fun getNetworkTypeLabel(context: PlatformContext): String
}

fun resolvePlaybackDefaultQualityId(
    storedQuality: Int,
    autoHighestEnabled: Boolean,
    isLoggedIn: Boolean,
    isVip: Boolean,
): Int {
    if (autoHighestEnabled) {
        return VideoQuality.SUPER_8K.code
    }
    return resolvePlayableDefaultQualityId(
        storedQuality = storedQuality,
        isLoggedIn = isLoggedIn,
        isVip = isVip,
    )
}

fun shouldRefreshVipStatusBeforeResolvingDefaultQuality(
    storedQuality: Int,
    autoHighestEnabled: Boolean,
    isLoggedIn: Boolean,
    cachedIsVip: Boolean,
): Boolean {
    if (!isLoggedIn || cachedIsVip) return false
    return autoHighestEnabled || storedQuality > 80
}

@Suppress("UNUSED_PARAMETER")
fun resolvePlayableDefaultQualityId(
    storedQuality: Int,
    isLoggedIn: Boolean,
    isVip: Boolean,
): Int = storedQuality.takeIf { it > 0 } ?: 64
