package com.android.purebilibili.feature.audio.ambient

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 独立混入听视频的环境白噪音控制器（Android 使用 AudioTrack，Desktop 使用 javax.sound.sampled）。
 */
object AmbientNoiseMixer {
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AmbientNoiseUiState())
    val state = _state.asStateFlow()

    private var streamJob: Job? = null
    private var generation = 0L

    fun selectPreset(preset: AmbientNoisePreset) {
        synchronized(lock) {
            if (preset == AmbientNoisePreset.NONE) {
                stopInternalLocked(keepPreset = false)
                return
            }
            if (_state.value.preset == preset && streamJob?.isActive == true) return

            streamJob?.cancel()
            val owner = ++generation
            _state.update { it.copy(preset = preset, isPlaying = true) }
            streamJob = scope.launch {
                try {
                    runPlatformAmbientNoiseStream(
                        preset = preset,
                        volumeProvider = { _state.value.volume },
                        onOutputDisconnect = { stopOnOutputDisconnect(owner) },
                    )
                } finally {
                    finishStream(owner)
                }
            }
        }
    }

    fun setVolume(volume: Float) {
        _state.update { it.copy(volume = normalizeAmbientNoiseVolume(volume)) }
    }

    fun stop() {
        synchronized(lock) {
            stopInternalLocked(keepPreset = false)
        }
    }

    private fun stopOnOutputDisconnect(owner: Long) {
        synchronized(lock) {
            if (generation == owner) stopInternalLocked(keepPreset = true)
        }
    }

    private fun stopInternalLocked(keepPreset: Boolean) {
        generation++
        streamJob?.cancel()
        streamJob = null
        _state.update {
            it.copy(preset = if (keepPreset) it.preset else AmbientNoisePreset.NONE, isPlaying = false)
        }
    }

    private fun finishStream(owner: Long) {
        synchronized(lock) {
            if (generation == owner) {
                streamJob = null
                _state.update { it.copy(preset = AmbientNoisePreset.NONE, isPlaying = false) }
            }
        }
    }
}

internal expect suspend fun runPlatformAmbientNoiseStream(
    preset: AmbientNoisePreset,
    volumeProvider: () -> Float,
    onOutputDisconnect: () -> Unit,
)
