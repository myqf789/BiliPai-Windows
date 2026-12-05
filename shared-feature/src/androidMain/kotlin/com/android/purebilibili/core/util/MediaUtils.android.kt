package com.android.purebilibili.core.util

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import androidx.media3.common.MimeTypes
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.PlayerSettingsCache
import java.util.concurrent.ConcurrentHashMap

fun isHardwareVideoDecoderInfo(
    codecName: String,
    sdkInt: Int = Build.VERSION.SDK_INT,
    isHardwareAcceleratedApi29: Boolean = false,
): Boolean {
    if (sdkInt >= Build.VERSION_CODES.Q) return isHardwareAcceleratedApi29
    val lower = codecName.lowercase()
    return !lower.startsWith("omx.google.") &&
        !lower.startsWith("c2.android.") &&
        !lower.startsWith("omx.ffmpeg.")
}

actual object MediaUtils {
    private val decoderSupportCache = ConcurrentHashMap<String, Boolean>()

    actual fun isHevcSupported(): Boolean = hasDecoder("video/hevc")

    actual fun isHardwareHevcSupported(): Boolean = hasHardwareDecoder("video/hevc")

    actual fun isAv1Supported(): Boolean = hasDecoder("video/av01")

    actual fun isHardwareAv1Supported(): Boolean = hasHardwareDecoder("video/av01")

    actual fun isHevcSupportedForPlayback(preferHardware: Boolean): Boolean =
        if (preferHardware) isHardwareHevcSupported() else isHevcSupported()

    actual fun isHevcSupportedForPlayback(context: PlatformContext?): Boolean =
        isHevcSupportedForPlayback(
            preferHardware = context?.let { PlayerSettingsCache.isHwDecodeEnabled(it) } ?: true,
        )

    actual fun isAv1SupportedForPlayback(preferHardware: Boolean): Boolean =
        if (preferHardware) isHardwareAv1Supported() else isAv1Supported()

    actual fun isAv1SupportedForPlayback(context: PlatformContext?): Boolean =
        isAv1SupportedForPlayback(
            preferHardware = context?.let { PlayerSettingsCache.isHwDecodeEnabled(it) } ?: true,
        )

    actual fun isDolbyAtmosAudioSupported(): Boolean =
        isPlatformDolbyAudioDecoderSupported() || isDolbySoftwareAudioDecoderSupported()

    actual fun isPlatformDolbyAudioDecoderSupported(): Boolean =
        hasDecoder(MimeTypes.AUDIO_E_AC3) || hasDecoder(MimeTypes.AUDIO_E_AC3_JOC)

    @SuppressLint("UnsafeOptInUsageError")
    actual fun isDolbySoftwareAudioDecoderSupported(): Boolean {
        return runCatching {
            val clazz = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
            val method = clazz.getMethod("supportsFormat", String::class.java)
            method.invoke(null, MimeTypes.AUDIO_E_AC3) as? Boolean ?: false
        }.onFailure { error ->
            Logger.e("MediaUtils", "Failed to load bundled E-AC-3 decoder", error)
        }.getOrDefault(false)
    }

    actual fun isDolbySoftwareAudioDecoderRequired(): Boolean =
        !isPlatformDolbyAudioDecoderSupported() && isDolbySoftwareAudioDecoderSupported()

    actual fun isHdrSupported(context: PlatformContext?): Boolean {
        if (!hasHevcMain10Decoder() || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false
        }
        if (context == null) return true
        return hasHdrDisplaySupport(context)
    }

    actual fun isDolbyVisionSupported(context: PlatformContext?): Boolean {
        val hasDolbyDecoder = hasDecoder("video/dolby-vision") || hasDecoder("video/dvhe") || hasDecoder("video/dvav")
        if (!hasDolbyDecoder || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false
        }
        if (context == null) return true
        return hasDolbyVisionDisplaySupport(context)
    }

    private fun hasHdrDisplaySupport(context: Context): Boolean =
        supportsHdr10Types(getSupportedHdrTypes(context))

    private fun hasHevcMain10Decoder(): Boolean = decoderSupportCache.getOrPut("hevc-main10") {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
            !codec.isEncoder && codec.supportedTypes.any { type ->
                type.equals("video/hevc", ignoreCase = true) &&
                    codec.getCapabilitiesForType(type).profileLevels.any { profile ->
                        profile.profile == CodecProfileLevel.HEVCProfileMain10 ||
                            profile.profile == CodecProfileLevel.HEVCProfileMain10HDR10 ||
                            (Build.VERSION.SDK_INT >= 29 &&
                                profile.profile == CodecProfileLevel.HEVCProfileMain10HDR10Plus)
                    }
            }
        }
    }

    fun supportsHdr10Types(supportedHdrTypes: IntArray?): Boolean =
        supportedHdrTypes?.any { type ->
            type == Display.HdrCapabilities.HDR_TYPE_HDR10 ||
                (Build.VERSION.SDK_INT >= 29 && type == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS)
        } == true

    private fun hasDolbyVisionDisplaySupport(context: Context): Boolean =
        supportsDolbyVisionType(getSupportedHdrTypes(context))

    private fun getSupportedHdrTypes(context: Context): IntArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        return try {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            display?.hdrCapabilities?.supportedHdrTypes
        } catch (e: Exception) {
            Logger.e("MediaUtils", "Failed to read display HDR capabilities", e)
            null
        }
    }

    fun supportsDolbyVisionType(supportedHdrTypes: IntArray?): Boolean {
        val types = supportedHdrTypes ?: return false
        if (types.isEmpty()) return false
        return types.contains(Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)
    }

    private fun hasDecoder(mimeType: String): Boolean {
        decoderSupportCache[mimeType]?.let { return it }
        val supported = queryDecoderSupport(mimeType, requireHardware = false)
        decoderSupportCache[mimeType] = supported
        return supported
    }

    private fun hasHardwareDecoder(mimeType: String): Boolean {
        val cacheKey = "hw:$mimeType"
        decoderSupportCache[cacheKey]?.let { return it }
        val supported = queryDecoderSupport(mimeType, requireHardware = true)
        decoderSupportCache[cacheKey] = supported
        return supported
    }

    private fun queryDecoderSupport(mimeType: String, requireHardware: Boolean): Boolean {
        try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (codec in list.codecInfos) {
                if (codec.isEncoder) continue
                if (requireHardware) {
                    val isHardware = isHardwareVideoDecoderInfo(
                        codecName = codec.name,
                        sdkInt = Build.VERSION.SDK_INT,
                        isHardwareAcceleratedApi29 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && codec.isHardwareAccelerated,
                    )
                    if (!isHardware) continue
                }
                for (type in codec.supportedTypes) {
                    if (type.equals(mimeType, ignoreCase = true)) return true
                }
            }
        } catch (e: Exception) {
            Logger.e("MediaUtils", "Failed to check decoder support for $mimeType (requireHardware=$requireHardware)", e)
        }
        return false
    }
}
