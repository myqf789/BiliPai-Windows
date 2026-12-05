package com.android.purebilibili.feature.video.ui.components

import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal actual suspend fun runBluetoothAvSyncCalibratorAudioLoop(
    clickPcm: ShortArray,
    sampleRateHz: Int,
    beatPeriodMs: Long,
    currentOffsetMs: () -> Long,
    onFlashChanged: (Boolean) -> Unit,
) {
    val pcmBytes = ByteArray(clickPcm.size * 2).also { bytes ->
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(clickPcm)
    }
    val format = AudioFormat(sampleRateHz.toFloat(), 16, 1, true, false)
    val info = DataLine.Info(SourceDataLine::class.java, format)
    var line: SourceDataLine? = null
    try {
        val opened = withContext(Dispatchers.IO) {
            if (!AudioSystem.isLineSupported(info)) {
                throw UnsupportedOperationException("No PCM audio line available")
            }
            (AudioSystem.getLine(info) as SourceDataLine).apply {
                open(format)
                start()
            }.also { line = it }
        }
        while (kotlin.coroutines.coroutineContext.isActive) {
            val offset = currentOffsetMs()
            coroutineScope {
                launch {
                    if (offset < 0) delay(-offset)
                    onFlashChanged(true)
                    delay(70L)
                    onFlashChanged(false)
                }
                launch {
                    if (offset > 0) delay(offset)
                    withContext(Dispatchers.IO) {
                        opened.write(pcmBytes, 0, pcmBytes.size)
                    }
                }
                delay(beatPeriodMs)
            }
        }
    } finally {
        onFlashChanged(false)
        withContext(NonCancellable + Dispatchers.IO) {
            line?.let {
                runCatching { it.stop() }
                runCatching { it.close() }
            }
        }
    }
}
