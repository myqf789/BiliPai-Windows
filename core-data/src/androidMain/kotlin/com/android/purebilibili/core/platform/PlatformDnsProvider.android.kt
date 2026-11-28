package com.android.purebilibili.core.platform

import android.os.Build
import okhttp3.Dns
import okhttp3.DnsCache
import okhttp3.android.AndroidDns

actual object PlatformDnsProvider {
    private val sharedAndroidDnsCacheLock = Any()

    @Volatile
    private var sharedAndroidDnsCache: DnsCache? = null

    private fun getOrCreateAndroidDnsCache(): DnsCache {
        sharedAndroidDnsCache?.let { return it }
        return synchronized(sharedAndroidDnsCacheLock) {
            sharedAndroidDnsCache ?: DnsCache().also { sharedAndroidDnsCache = it }
        }
    }

    actual fun createPlatformPrimaryDnsOrNull(allowHardcodedIpFallback: Boolean): Dns? {
        if (Build.VERSION.SDK_INT >= 37 && !allowHardcodedIpFallback) {
            return AndroidDns(
                dnsCache = getOrCreateAndroidDnsCache(),
                includeServiceMetadata = true,
            )
        }
        return null
    }

    actual fun clearPlatformCache() {
        sharedAndroidDnsCache?.evictAll()
    }
}
