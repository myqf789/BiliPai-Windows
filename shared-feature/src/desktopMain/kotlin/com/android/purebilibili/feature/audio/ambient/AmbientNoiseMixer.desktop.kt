package com.android.purebilibili.feature.audio.ambient

import com.android.purebilibili.core.platform.PlatformLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToInt

private const val AMBIENT_DESKTOP_TAG = "AmbientNoiseMixer"

internal actual suspend fun runPlatformAmbientNoiseStream(
    preset: AmbientNoisePreset,
    volumeProvider: () -> Float,
    onOutputDisconnect: () -> Unit,
) {
    var line: SourceDataLine? = null
    try {
        val format = AudioFormat(
            AMBIENT_NOISE_SAMPLE_RATE_HZ.toFloat(),
            16,
            1,
            true,
            false,
        )
        val info = DataLine.Info(SourceDataLine::class.java, format)
        if (!AudioSystem.isLineSupported(info)) {
            PlatformLog.w(AMBIENT_DESKTOP_TAG, "Desktop audio line is not supported for ambient noise")
            return
        }
        val bufferSamples = 2048
        val pcm = ShortArray(bufferSamples)
        val bytes = ByteArray(bufferSamples * 2)
        val synth = AmbientNoiseSynthesizer()
        val opened = (AudioSystem.getLine(info) as SourceDataLine).also {
            it.open(format, bytes.size * 4)
            it.start()
            line = it
        }
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        while (coroutine.isActive) {
            val volume = volumeProvider().coerceIn(0f, 1f)
            synth.fillBuffer(preset, pcm)
            for (i in pcm.indices) {
                val scaled = (pcm[i] * volume).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val byteIdx = i * 2
                bytes[byteIdx] = (scaled and 0xFF).toByte()
                bytes[byteIdx + 1] = ((scaled ushr 8) and 0xFF).toByte()
            }
            val written = opened.write(bytes, 0, bytes.size)
            if (written < 0) break
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: LineUnavailableException) {
        PlatformLog.w(AMBIENT_DESKTOP_TAG, "Desktop audio line unavailable", error)
    } catch (error: IllegalStateException) {
        PlatformLog.w(AMBIENT_DESKTOP_TAG, "Desktop ambient audio stream stopped", error)
    } catch (error: IllegalArgumentException) {
        PlatformLog.w(AMBIENT_DESKTOP_TAG, "Unable to initialize desktop ambient audio", error)
    } finally {
        runCatching {
            line?.stop()
            line?.flush()
            line?.close()
        }
    }
}
