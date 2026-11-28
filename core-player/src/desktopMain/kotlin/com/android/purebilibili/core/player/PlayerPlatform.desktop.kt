package com.android.purebilibili.core.player

import com.android.purebilibili.core.platform.PlatformContext

internal actual fun loadLegacyProgressEntries(
    context: PlatformContext,
    storeName: String,
): Map<String, Long> = emptyMap()

internal actual fun clearLegacyProgressEntries(
    context: PlatformContext,
    storeName: String,
) = Unit
