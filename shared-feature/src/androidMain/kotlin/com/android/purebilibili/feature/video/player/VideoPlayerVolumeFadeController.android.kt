package com.android.purebilibili.feature.video.player

import android.os.SystemClock
import androidx.media3.common.Player
import com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_STEP_MS
import com.android.purebilibili.feature.audio.player.computeSleepTimerFadeVolumeFactor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 管理单个播放器在定时关闭结束前的平滑音量淡出，以及蓝牙/通话恢复淡入。
 * 所有 Player 音量读写均在 Main 线程执行；无论自然完成还是中途取消，都会恢复原始音量。
 */
internal class VideoPlayerVolumeFadeController {
    private var activePlayer: Player? = null
    private var savedOriginalVolume: Float? = null
    private var fadeGeneration = 0L

    fun originalVolumeFor(player: Player): Float? =
        savedOriginalVolume.takeIf { activePlayer === player }

    fun cancelAndRestore(player: Player? = null) {
        val target = activePlayer ?: return
        if (player != null && target !== player) return
        val original = savedOriginalVolume
        fadeGeneration++
        activePlayer = null
        savedOriginalVolume = null
        if (original != null) {
            target.volume = original
        }
    }

    suspend fun fadeOutAndFinish(
        player: Player,
        fadeWindowMs: Long,
        onFinish: () -> Unit,
    ) = withContext(Dispatchers.Main.immediate) {
        if (fadeWindowMs <= 0L) {
            cancelAndRestore(player)
            onFinish()
            return@withContext
        }

        val originalVolume = savedOriginalVolume
            ?.takeIf { activePlayer === player }
            ?: player.volume.coerceIn(0f, 1f)
        val generation = ++fadeGeneration
        activePlayer = player
        savedOriginalVolume = originalVolume

        val startMs = SystemClock.elapsedRealtime()
        try {
            while (fadeGeneration == generation) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (elapsed >= fadeWindowMs) break
                val factor = computeSleepTimerFadeVolumeFactor(elapsed, fadeWindowMs)
                player.volume = (originalVolume * factor).coerceIn(0f, 1f)
                val nextDelay = minOf(SLEEP_TIMER_FADE_STEP_MS, (fadeWindowMs - elapsed).coerceAtLeast(16L))
                delay(nextDelay)
            }
            if (fadeGeneration != generation) return@withContext
            player.volume = 0f
            activePlayer = null
            savedOriginalVolume = null
            onFinish()
            player.volume = originalVolume
        } catch (cancelled: CancellationException) {
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = originalVolume
            }
            throw cancelled
        }
    }

    suspend fun fadeIn(
        player: Player,
        targetVolume: Float,
        durationMs: Long,
    ) = withContext(Dispatchers.Main.immediate) {
        val safeTarget = targetVolume.coerceIn(0f, 1f)
        if (durationMs <= 0L || safeTarget <= 0.001f) {
            cancelAndRestore(player)
            player.volume = safeTarget
            return@withContext
        }
        val generation = ++fadeGeneration
        activePlayer = player
        savedOriginalVolume = safeTarget
        player.volume = 0f
        val startMs = SystemClock.elapsedRealtime()
        try {
            while (fadeGeneration == generation) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (elapsed >= durationMs) break
                val progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                val curved = 1f - (1f - progress) * (1f - progress)
                player.volume = (safeTarget * curved).coerceIn(0f, 1f)
                val nextDelay = minOf(16L, durationMs - elapsed)
                delay(nextDelay)
            }
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = safeTarget
            }
        } catch (cancelled: CancellationException) {
            if (fadeGeneration == generation) {
                activePlayer = null
                savedOriginalVolume = null
                player.volume = safeTarget
            }
            throw cancelled
        }
    }
}
