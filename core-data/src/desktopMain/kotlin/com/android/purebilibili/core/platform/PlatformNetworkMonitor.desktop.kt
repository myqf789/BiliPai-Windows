package com.android.purebilibili.core.platform

actual object PlatformNetworkMonitor {
    actual fun registerDnsInvalidation(
        context: PlatformContext,
        onInvalidateDns: () -> Unit,
        onFirstNetworkAvailable: (Boolean) -> Unit,
    ) {
        onFirstNetworkAvailable(true)
    }
}
