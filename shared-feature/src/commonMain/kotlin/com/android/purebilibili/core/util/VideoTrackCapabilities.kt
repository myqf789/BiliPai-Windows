package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.response.DashVideo

data class VideoTrackDecoderSupport(
    val supported: Boolean,
    val hardware: Boolean,
    val software: Boolean,
)

data class VideoTrackCapabilityCacheKey(
    val codecs: String,
    val width: Int,
    val height: Int,
    val frameRate: String,
)

fun resolveVideoTrackCapabilityCacheKey(track: DashVideo): VideoTrackCapabilityCacheKey =
    VideoTrackCapabilityCacheKey(
        codecs = track.codecs.trim(),
        width = track.width.coerceAtLeast(0),
        height = track.height.coerceAtLeast(0),
        frameRate = track.frameRate.trim(),
    )

/** 仅在同画质内优先匹配解码偏好，避免用低画质硬解替代用户选择的高画质。 */
fun selectPlayableVideoTracks(
    tracks: List<DashVideo>,
    preferHardware: Boolean,
    support: (DashVideo) -> VideoTrackDecoderSupport,
): List<DashVideo> = tracks
    .filter { it.getValidUrl().isNotBlank() }
    .map { it to support(it) }
    .filter { it.second.supported }
    .groupBy { it.first.id }
    .values
    .flatMap { atQuality ->
        val preferred = atQuality.filter { (_, capability) ->
            if (preferHardware) capability.hardware else capability.software
        }
        (preferred.ifEmpty { atQuality }).map { it.first }
    }

expect object VideoTrackCapabilities {
    val MAX_CACHE_ENTRIES: Int
    fun getOrQuerySupport(
        track: DashVideo,
        query: (DashVideo) -> VideoTrackDecoderSupport,
    ): VideoTrackDecoderSupport
    fun clearCacheForTest()
    fun filterForPlayback(context: PlatformContext, tracks: List<DashVideo>): List<DashVideo>
}
