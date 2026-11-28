package com.android.purebilibili.core.player

import android.content.Context
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

internal actual fun loadLegacyProgressEntries(
    context: PlatformContext,
    storeName: String,
): Map<String, Long> {
    val prefs = context.appScopeContext().getSharedPreferences(storeName, Context.MODE_PRIVATE)
    val result = LinkedHashMap<String, Long>()
    prefs.all.forEach { (key, value) ->
        if (value is Long && value > 0L) {
            result[key] = value
        }
    }
    return result
}

internal actual fun clearLegacyProgressEntries(
    context: PlatformContext,
    storeName: String,
) {
    context.appScopeContext()
        .getSharedPreferences(storeName, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
}
