package com.android.purebilibili.core.platform

expect object PlatformNetworkMonitor {
    fun registerDnsInvalidation(
        context: PlatformContext,
        onInvalidateDns: () -> Unit,
        onFirstNetworkAvailable: (Boolean) -> Unit,
    )
}
