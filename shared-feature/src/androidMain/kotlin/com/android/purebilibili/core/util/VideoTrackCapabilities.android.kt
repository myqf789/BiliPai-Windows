@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.util

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.PlayerSettingsCache
import com.android.purebilibili.data.model.response.DashVideo
import java.util.LinkedHashMap

/** 保留完整 codecs 字符串，让 Media3 检查 profile、level、位深以及尺寸/帧率。 */
fun buildVideoTrackCapabilityFormat(track: DashVideo): Format {
    val frameRateParts = track.frameRate.split('/', limit = 2)
    val frameRate = if (frameRateParts.size == 2) {
        val numerator = frameRateParts[0].toFloatOrNull()
        val denominator = frameRateParts[1].toFloatOrNull()
        if (numerator != null && denominator != null && denominator > 0f) numerator / denominator else null
    } else track.frameRate.toFloatOrNull()
    return Format.Builder()
        .setSampleMimeType(MimeTypes.getVideoMediaMimeType(track.codecs))
        .setCodecs(track.codecs)
        .setWidth(track.width.takeIf { it > 0 } ?: Format.NO_VALUE)
        .setHeight(track.height.takeIf { it > 0 } ?: Format.NO_VALUE)
        .setFrameRate(frameRate?.takeIf { it.isFinite() && it > 0f } ?: Format.NO_VALUE.toFloat())
        .build()
}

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

    actual fun filterForPlayback(context: PlatformContext, tracks: List<DashVideo>): List<DashVideo> {
        val appContext = context.applicationContext
        return selectPlayableVideoTracks(tracks, PlayerSettingsCache.isHwDecodeEnabled(appContext)) { track ->
            getOrQuerySupport(track) { candidate ->
                val format = buildVideoTrackCapabilityFormat(candidate)
                if (format.sampleMimeType == null) {
                    VideoTrackDecoderSupport(supported = false, hardware = false, software = false)
                } else {
                    val decoders = MediaCodecUtil.getDecoderInfosSoftMatch(
                        MediaCodecSelector.DEFAULT, format, false, false,
                    ).filter { it.isFormatSupported(appContext, format) }
                    VideoTrackDecoderSupport(
                        supported = decoders.isNotEmpty(),
                        hardware = decoders.any { it.hardwareAccelerated },
                        software = decoders.any { it.softwareOnly },
                    )
                }
            }
        }
    }
}
