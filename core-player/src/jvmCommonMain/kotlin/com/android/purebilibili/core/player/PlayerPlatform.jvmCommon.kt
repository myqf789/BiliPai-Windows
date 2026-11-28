package com.android.purebilibili.core.player

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.TokenManager

internal actual class PlatformLock {
    private val monitor = Any()

    actual fun <T> withLock(block: () -> T): T = synchronized(monitor) { block() }
}

internal actual fun currentEpochTimeMs(): Long = System.currentTimeMillis()

internal actual fun resolveDefaultWatchHistoryAccountMid(context: PlatformContext?): Long {
    val purposeMid = if (context != null) {
        AccountSessionStore.getPurposeAccountMid(context, AccountPurpose.WATCH_HISTORY)
    } else {
        null
    }
    return (purposeMid ?: TokenManager.accountIdentity.value.mid ?: TokenManager.midCache ?: 0L)
        .coerceAtLeast(0L)
}
