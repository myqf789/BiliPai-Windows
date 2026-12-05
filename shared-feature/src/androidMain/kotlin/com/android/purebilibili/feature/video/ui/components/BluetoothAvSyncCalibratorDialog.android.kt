package com.android.purebilibili.feature.video.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
    var track: AudioTrack? = null
    try {
        val audioTrack = withContext(Dispatchers.IO) {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRateHz)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(
                    maxOf(
                        clickPcm.size * 2,
                        AudioTrack.getMinBufferSize(
                            sampleRateHz,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                        ),
                    )
                )
                .build()
                .also { track = it }
                .apply { play() }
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
                        check(audioTrack.write(clickPcm, 0, clickPcm.size) == clickPcm.size)
                    }
                }
                delay(beatPeriodMs)
            }
        }
    } finally {
        onFlashChanged(false)
        withContext(NonCancellable + Dispatchers.IO) { track?.release() }
    }
}
