package com.android.purebilibili.core.platform

import okhttp3.Dns

expect object PlatformDnsProvider {
    fun createPlatformPrimaryDnsOrNull(allowHardcodedIpFallback: Boolean): Dns?
    fun clearPlatformCache()
}
