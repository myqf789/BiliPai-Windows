package com.android.purebilibili.core.player

import com.android.purebilibili.core.platform.PlatformContext

internal expect class PlatformLock() {
    fun <T> withLock(block: () -> T): T
}

internal expect fun currentEpochTimeMs(): Long

internal expect fun resolveDefaultWatchHistoryAccountMid(context: PlatformContext?): Long

internal expect fun loadLegacyProgressEntries(context: PlatformContext, storeName: String): Map<String, Long>

internal expect fun clearLegacyProgressEntries(context: PlatformContext, storeName: String)
