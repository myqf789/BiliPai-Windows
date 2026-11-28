package com.android.purebilibili.core.platform

import okhttp3.Dns

actual object PlatformDnsProvider {
    actual fun createPlatformPrimaryDnsOrNull(allowHardcodedIpFallback: Boolean): Dns? = null

    actual fun clearPlatformCache() = Unit
}
