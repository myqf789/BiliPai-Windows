package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.response.DashVideo
import java.util.LinkedHashMap

actual object VideoTrackCapabilities {
    actual val MAX_CACHE_ENTRIES: Int = 256
    private val cacheLock = Any()
    private val supportCache = object : LinkedHashMap<VideoTrackCapabilityCacheKey, VideoTrackDecoderSupport>(
        MAX_CACHE_ENTRIES + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<VideoTrackCapabilityCacheKey, VideoTrackDecoderSupport>?,
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    actual fun getOrQuerySupport(
        track: DashVideo,
        query: (DashVideo) -> VideoTrackDecoderSupport,
    ): VideoTrackDecoderSupport {
        val key = resolveVideoTrackCapabilityCacheKey(track)
        synchronized(cacheLock) {
            supportCache[key]?.let { return it }
        }
        val resolved = query(track)
        synchronized(cacheLock) {
            supportCache[key] = resolved
        }
        return resolved
    }

    actual fun clearCacheForTest() {
        synchronized(cacheLock) {
            supportCache.clear()
        }
    }

    actual fun filterForPlayback(context: PlatformContext, tracks: List<DashVideo>): List<DashVideo> =
        tracks.filter { it.getValidUrl().isNotBlank() }
}
