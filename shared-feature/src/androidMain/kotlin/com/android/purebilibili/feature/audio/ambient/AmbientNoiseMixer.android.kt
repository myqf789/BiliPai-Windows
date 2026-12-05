package com.android.purebilibili.feature.audio.ambient

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.audio.AudioOutputRouteKind
import com.android.purebilibili.core.player.audio.shouldPauseAmbientNoiseOnRouteTransition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlin.concurrent.Volatile

private const val AMBIENT_ANDROID_TAG = "AmbientNoiseMixer"

/**
 * Optional Android-only hooks so `:app` can supply live `AudioOutputRouteMonitor` state
 * without introducing a `:shared-feature -> :app` dependency.
 */
object AndroidAmbientNoiseRouteHooks {
    @Volatile
    var currentRouteProvider: () -> AudioOutputDeviceInfo = {
        AudioOutputDeviceInfo(AudioOutputRouteKind.UNKNOWN)
    }

    @Volatile
    var routeDescriber: ((AudioDeviceInfo) -> AudioOutputDeviceInfo)? = null
}

internal actual suspend fun runPlatformAmbientNoiseStream(
    preset: AmbientNoisePreset,
    volumeProvider: () -> Float,
    onOutputDisconnect: () -> Unit,
) {
    var track: AudioTrack? = null
    var routeListener: AudioRouting.OnRoutingChangedListener? = null
    try {
        val minBufferSize = AudioTrack.getMinBufferSize(
            AMBIENT_NOISE_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)
        val bufferSize = minBufferSize * 2
        val pcm = ShortArray((bufferSize / 2).coerceIn(1024, 4096))
        val synth = AmbientNoiseSynthesizer()
        val output = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AMBIENT_NOISE_SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSize)
            .build()
            .also { track = it }
        var previousRoute = AndroidAmbientNoiseRouteHooks.currentRouteProvider()
        val listener = AudioRouting.OnRoutingChangedListener { routing ->
            val device = routing.routedDevice ?: return@OnRoutingChangedListener
            val route = AndroidAmbientNoiseRouteHooks.routeDescriber?.invoke(device)
                ?: describeAndroidDeviceInfo(device)
            if (shouldPauseAmbientNoiseOnRouteTransition(previousRoute, route)) {
                onOutputDisconnect()
            }
            previousRoute = route
        }
        routeListener = listener
        output.addOnRoutingChangedListener(listener, Handler(Looper.getMainLooper()))
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        var appliedVolume = volumeProvider()
        output.setVolume(appliedVolume)
        output.play()
        while (coroutine.isActive) {
            val volume = volumeProvider()
            if (volume != appliedVolume) {
                output.setVolume(volume)
                appliedVolume = volume
            }
            synth.fillBuffer(preset, pcm)
            if (output.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) < 0) break
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: IllegalStateException) {
        PlatformLog.w(AMBIENT_ANDROID_TAG, "Ambient audio stream stopped", error)
    } catch (error: IllegalArgumentException) {
        PlatformLog.w(AMBIENT_ANDROID_TAG, "Unable to initialize ambient audio", error)
    } finally {
        track?.let { output ->
            routeListener?.let(output::removeOnRoutingChangedListener)
            output.release()
        }
    }
}

private fun describeAndroidDeviceInfo(device: AudioDeviceInfo): AudioOutputDeviceInfo {
    val kind = when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> AudioOutputRouteKind.BLUETOOTH_A2DP
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> AudioOutputRouteKind.BLUETOOTH_SCO
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioOutputRouteKind.WIRED_HEADSET
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_USB_HEADSET -> AudioOutputRouteKind.USB_AUDIO
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioOutputRouteKind.SPEAKER
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET || device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) {
            AudioOutputRouteKind.BLUETOOTH_LE_AUDIO
        } else {
            AudioOutputRouteKind.OTHER
        }
    }
    return AudioOutputDeviceInfo(
        kind = kind,
        productName = device.productName?.toString()?.trim().orEmpty(),
        deviceId = device.id,
        address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) device.address else "",
    )
}
