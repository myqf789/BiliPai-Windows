package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.EmotePackage

/**
 * Cached emote shortcode -> image URL map for dynamic rich text.
 *
 * Loads `business=dynamic` first (see bilibili-API-collect emoji docs), then merges
 * `business=reply` so common yellow-face shortcodes still resolve when a feed only
 * returns plain text with `[表情]` tokens.
 */
expect object DynamicEmoteCatalog {
    fun clear()
    fun snapshot(): Map<String, String>
    fun snapshotPackages(): List<EmotePackage>
    fun currentSessionKey(): DynamicEmoteCatalogSessionKey
    suspend fun ensureLoaded(): Map<String, String>
    suspend fun ensurePackagesLoaded(): List<EmotePackage>
}

data class DynamicEmoteCatalogSessionKey(
    val mid: Long,
    val authenticated: Boolean,
)

internal const val DYNAMIC_EMOTE_RETRY_INTERVAL_MS = 30_000L

internal fun shouldReloadDynamicEmoteCatalog(
    requestedSessionKey: DynamicEmoteCatalogSessionKey,
    loadedSessionKey: DynamicEmoteCatalogSessionKey?,
    fullyLoaded: Boolean,
    lastAttemptMs: Long,
    nowMs: Long,
): Boolean {
    if (loadedSessionKey != requestedSessionKey) return true
    if (fullyLoaded) return false
    return nowMs - lastAttemptMs >= DYNAMIC_EMOTE_RETRY_INTERVAL_MS
}
