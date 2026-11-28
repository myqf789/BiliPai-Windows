package com.android.purebilibili.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext

actual object NetworkUtils {
    fun getActiveNetworkCapabilities(context: Context): NetworkCapabilities? {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return null
        return manager.getNetworkCapabilities(network)
    }

    actual fun isNetworkAvailable(context: PlatformContext): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    actual fun isWifi(context: PlatformContext): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    actual fun isMobileData(context: PlatformContext): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    actual fun getDefaultQualityId(context: PlatformContext, isOnWifi: Boolean): Int {
        val prefs = KeyValueStoreFactory.open(context, "quality_settings")
        val quality = if (isOnWifi) prefs.getInt("wifi_quality", 80) else prefs.getInt("mobile_quality", 64)
        Logger.d("NetworkUtils", " 获取默认画质: isWifi=$isOnWifi, quality=$quality")
        return quality
    }

    actual fun getPlayableDefaultQualityId(
        context: PlatformContext,
        isLoggedIn: Boolean,
        isVip: Boolean,
    ): Int {
        val autoHighestEnabled = KeyValueStoreFactory.open(context, "quality_settings")
            .getBoolean("auto_highest_quality", false)
        val storedQuality = getDefaultQualityId(context)
        val effectiveQuality = resolvePlaybackDefaultQualityId(
            storedQuality = storedQuality,
            autoHighestEnabled = autoHighestEnabled,
            isLoggedIn = isLoggedIn,
            isVip = isVip,
        )
        Logger.d(
            "NetworkUtils",
            " 获取有效默认画质: stored=$storedQuality, autoHighest=$autoHighestEnabled, effective=$effectiveQuality, isLoggedIn=$isLoggedIn, isVip=$isVip"
        )
        return effectiveQuality
    }

    actual fun getNetworkTypeLabel(context: PlatformContext): String {
        return when {
            isWifi(context) -> "WiFi"
            isMobileData(context) -> "移动数据"
            else -> "未连接"
        }
    }
}
