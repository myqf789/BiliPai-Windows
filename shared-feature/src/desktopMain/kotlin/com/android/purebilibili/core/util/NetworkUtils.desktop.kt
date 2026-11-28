package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import java.net.NetworkInterface

actual object NetworkUtils {
    actual fun isNetworkAvailable(context: PlatformContext): Boolean = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().any { it.isUp && !it.isLoopback }
    }.getOrDefault(true)

    actual fun isWifi(context: PlatformContext): Boolean = isNetworkAvailable(context)

    actual fun isMobileData(context: PlatformContext): Boolean = false

    actual fun getDefaultQualityId(context: PlatformContext, isOnWifi: Boolean): Int {
        val prefs = KeyValueStoreFactory.open(context, "quality_settings")
        val quality = if (isOnWifi) prefs.getInt("wifi_quality", 80) else prefs.getInt("mobile_quality", 64)
        PlatformLog.d("NetworkUtils", "获取默认画质: isWifi=$isOnWifi, quality=$quality")
        return quality
    }

    actual fun getPlayableDefaultQualityId(
        context: PlatformContext,
        isLoggedIn: Boolean,
        isVip: Boolean,
    ): Int {
        val prefs = KeyValueStoreFactory.open(context, "quality_settings")
        val autoHighestEnabled = prefs.getBoolean("auto_highest_quality", false)
        val storedQuality = getDefaultQualityId(context)
        return resolvePlaybackDefaultQualityId(
            storedQuality = storedQuality,
            autoHighestEnabled = autoHighestEnabled,
            isLoggedIn = isLoggedIn,
            isVip = isVip,
        )
    }

    actual fun getNetworkTypeLabel(context: PlatformContext): String =
        if (isNetworkAvailable(context)) "WiFi / 有线网络" else "未连接"
}
