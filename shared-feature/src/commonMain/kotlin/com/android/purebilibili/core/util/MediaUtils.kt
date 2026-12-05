package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext

expect object MediaUtils {
    fun isHevcSupported(): Boolean
    fun isHardwareHevcSupported(): Boolean
    fun isAv1Supported(): Boolean
    fun isHardwareAv1Supported(): Boolean
    fun isHevcSupportedForPlayback(preferHardware: Boolean): Boolean
    fun isHevcSupportedForPlayback(context: PlatformContext?): Boolean
    fun isAv1SupportedForPlayback(preferHardware: Boolean): Boolean
    fun isAv1SupportedForPlayback(context: PlatformContext?): Boolean
    fun isDolbyAtmosAudioSupported(): Boolean
    fun isPlatformDolbyAudioDecoderSupported(): Boolean
    fun isDolbySoftwareAudioDecoderSupported(): Boolean
    fun isDolbySoftwareAudioDecoderRequired(): Boolean
    fun isHdrSupported(context: PlatformContext? = null): Boolean
    fun isDolbyVisionSupported(context: PlatformContext? = null): Boolean
}
