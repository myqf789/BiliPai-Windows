package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext

/**
 * Desktop playback runs on libmpv + built-in FFmpeg + D3D11VA/DXVA2,
 * supporting HEVC, AV1, HDR tone-mapping, Dolby Vision, and E-AC-3 natively.
 */
actual object MediaUtils {
    actual fun isHevcSupported(): Boolean = true
    actual fun isHardwareHevcSupported(): Boolean = true
    actual fun isAv1Supported(): Boolean = true
    actual fun isHardwareAv1Supported(): Boolean = true
    actual fun isHevcSupportedForPlayback(preferHardware: Boolean): Boolean = true
    actual fun isHevcSupportedForPlayback(context: PlatformContext?): Boolean = true
    actual fun isAv1SupportedForPlayback(preferHardware: Boolean): Boolean = true
    actual fun isAv1SupportedForPlayback(context: PlatformContext?): Boolean = true
    actual fun isDolbyAtmosAudioSupported(): Boolean = true
    actual fun isPlatformDolbyAudioDecoderSupported(): Boolean = true
    actual fun isDolbySoftwareAudioDecoderSupported(): Boolean = true
    actual fun isDolbySoftwareAudioDecoderRequired(): Boolean = false
    actual fun isHdrSupported(context: PlatformContext?): Boolean = true
    actual fun isDolbyVisionSupported(context: PlatformContext?): Boolean = true
}
