@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.state

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.store.SettingsManager

const val NORMAL_PLAYER_TARGET_BUFFER_BYTES = 48 * 1024 * 1024
const val RESILIENT_PLAYER_TARGET_BUFFER_BYTES = 64 * 1024 * 1024

data class PlayerBufferPolicy(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    /** Forward-buffer target in wall-clock milliseconds, converted to media time at playback speed. */
    val earlyPlaybackMaxBufferMs: Int,
    val targetBufferBytes: Int = NORMAL_PLAYER_TARGET_BUFFER_BYTES,
)

fun resolvePlayerBufferPolicy(isOnWifi: Boolean, resilient: Boolean = false): PlayerBufferPolicy {
    val normal = if (isOnWifi) {
        PlayerBufferPolicy(
            minBufferMs = 10000,
            maxBufferMs = 40000,
            bufferForPlaybackMs = 700,
            bufferForPlaybackAfterRebufferMs = 1400,
            earlyPlaybackMaxBufferMs = 6000,
            targetBufferBytes = NORMAL_PLAYER_TARGET_BUFFER_BYTES,
        )
    } else {
        PlayerBufferPolicy(
            minBufferMs = 12000,
            maxBufferMs = 45000,
            bufferForPlaybackMs = 1000,
            bufferForPlaybackAfterRebufferMs = 2200,
            earlyPlaybackMaxBufferMs = 4000,
            targetBufferBytes = NORMAL_PLAYER_TARGET_BUFFER_BYTES,
        )
    }
    return if (!resilient) normal else normal.copy(
        minBufferMs = maxOf(normal.minBufferMs, 20_000),
        maxBufferMs = maxOf(normal.maxBufferMs, 50_000),
        bufferForPlaybackAfterRebufferMs = maxOf(normal.bufferForPlaybackAfterRebufferMs, 2_500),
        earlyPlaybackMaxBufferMs = maxOf(normal.earlyPlaybackMaxBufferMs, 15_000),
        targetBufferBytes = RESILIENT_PLAYER_TARGET_BUFFER_BYTES,
    )
}

/** 前段目标按实际播放时长折算，并始终覆盖起播/恢复门槛及测量余量。 */
fun resolveEarlyPlaybackBufferLimitUs(
    earlyPlaybackMaxBufferMs: Int,
    bufferForPlaybackMs: Int,
    bufferForPlaybackAfterRebufferMs: Int,
    playbackSpeed: Float,
): Long {
    val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val requiredUs = (maxOf(bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs) * 1_000.0 * speed).toLong()
    val targetUs = (earlyPlaybackMaxBufferMs * 1_000.0 * speed).toLong()
    return maxOf(targetUs, requiredUs + 250_000L)
}

/**
 * Avoid downloading far ahead until the viewer has committed to the first quarter of a VOD.
 *
 * Streams and media periods with an unknown duration keep the regular load-control behavior.
 */
fun shouldLimitEarlyPlaybackBuffer(
    playbackPositionUs: Long,
    mediaPeriodDurationUs: Long
): Boolean {
    if (playbackPositionUs < 0L || mediaPeriodDurationUs <= 0L) return false
    return playbackPositionUs < mediaPeriodDurationUs / 4L
}

/**
 * 进入详情的第一时刻 mediaPeriodId 可能为 null（period 尚未就绪），
 * 此时同样按「开头」限流，否则限流失效、一进页面就预缓冲满 maxBuffer。
 * 有 period 但时长未知（直播等）维持常规策略。
 */
fun shouldLimitEarlyPlaybackBufferForPeriod(
    hasKnownMediaPeriod: Boolean,
    playbackPositionUs: Long,
    mediaPeriodDurationUs: Long
): Boolean = !hasKnownMediaPeriod ||
    shouldLimitEarlyPlaybackBuffer(
        playbackPositionUs = playbackPositionUs,
        mediaPeriodDurationUs = mediaPeriodDurationUs
    )

/**
 * [DefaultLoadControl] has static duration thresholds. This wrapper caps only the forward
 * buffer for the first quarter, then delegates to the regular fast-buffering policy.
 */
private class FirstQuarterAwareLoadControl(
    private val delegate: LoadControl,
    private val earlyPlaybackMaxBufferMs: Int,
    private val bufferForPlaybackMs: Int,
    private val bufferForPlaybackAfterRebufferMs: Int,
) : LoadControl by delegate {
    private val period = Timeline.Period()

    // Kotlin interface delegation does not forward Java default methods. Media3 invokes these
    // PlayerId-based overloads directly, so forward them explicitly instead of falling back to
    // the deprecated defaults that throw "not implemented".
    override fun onPrepared(playerId: PlayerId) {
        delegate.onPrepared(playerId)
    }

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<ExoTrackSelection?>
    ) {
        delegate.onTracksSelected(parameters, trackGroups, trackSelections)
    }

    override fun onStopped(playerId: PlayerId) {
        delegate.onStopped(playerId)
    }

    override fun onReleased(playerId: PlayerId) {
        delegate.onReleased(playerId)
    }

    override fun getBackBufferDurationUs(playerId: PlayerId): Long =
        delegate.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        delegate.retainBackBufferFromKeyframe(playerId)

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val hasKnownMediaPeriod = parameters.mediaPeriodId != null
        val periodDurationUs = if (hasKnownMediaPeriod) {
            runCatching {
                parameters.timeline
                    .getPeriodByUid(parameters.mediaPeriodId!!.periodUid, period)
                    .durationUs
            }.getOrDefault(C.TIME_UNSET)
        } else {
            C.TIME_UNSET
        }
        val limitEarlyBuffer = shouldLimitEarlyPlaybackBufferForPeriod(
            hasKnownMediaPeriod = hasKnownMediaPeriod,
            playbackPositionUs = parameters.playbackPositionUs,
            mediaPeriodDurationUs = periodDurationUs
        )
        return if (limitEarlyBuffer) {
            parameters.bufferedDurationUs < resolveEarlyPlaybackBufferLimitUs(
                earlyPlaybackMaxBufferMs = earlyPlaybackMaxBufferMs,
                bufferForPlaybackMs = bufferForPlaybackMs,
                bufferForPlaybackAfterRebufferMs = bufferForPlaybackAfterRebufferMs,
                playbackSpeed = parameters.playbackSpeed,
            )
        } else {
            delegate.shouldContinueLoading(parameters)
        }
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        delegate.shouldStartPlayback(parameters)
}

/** 新播放器按当前网络和缓冲偏好创建；复用中的播放器保持现有配置。 */
fun createVideoLoadControl(context: Context): LoadControl {
    val policy = resolvePlayerBufferPolicy(
        isOnWifi = DataSaverState.get(context).isOnWifi,
        resilient = SettingsManager.getResilientVideoBufferSync(context),
    )
    return createVideoLoadControl(policy)
}

fun createVideoLoadControl(policy: PlayerBufferPolicy): LoadControl =
    FirstQuarterAwareLoadControl(
        delegate = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                policy.minBufferMs,
                policy.maxBufferMs,
                policy.bufferForPlaybackMs,
                policy.bufferForPlaybackAfterRebufferMs,
            )
            .setTargetBufferBytes(policy.targetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build(),
        earlyPlaybackMaxBufferMs = policy.earlyPlaybackMaxBufferMs,
        bufferForPlaybackMs = policy.bufferForPlaybackMs,
        bufferForPlaybackAfterRebufferMs = policy.bufferForPlaybackAfterRebufferMs,
    )

/** 短视频预览、实况动图与循环壁纸使用的轻量缓冲策略：更快首帧且显著降低内存上限。 */
fun createCompactPreviewLoadControl(): LoadControl =
    DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 2_500,
            /* maxBufferMs = */ 8_000,
            /* bufferForPlaybackMs = */ 350,
            /* bufferForPlaybackAfterRebufferMs = */ 700,
        )
        .setTargetBufferBytes(8 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

fun ExoPlayer.Builder.withCompactPreviewLoadControl(): ExoPlayer.Builder =
    setLoadControl(createCompactPreviewLoadControl())

/** 本地离线文件播放使用的紧凑缓冲策略：避免对本地存储做 50s/131MB 默认网络级预缓冲。 */
fun createLocalFileLoadControl(): LoadControl =
    DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 4_000,
            /* maxBufferMs = */ 10_000,
            /* bufferForPlaybackMs = */ 400,
            /* bufferForPlaybackAfterRebufferMs = */ 800,
        )
        .setTargetBufferBytes(16 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

fun ExoPlayer.Builder.withLocalFileLoadControl(): ExoPlayer.Builder =
    setLoadControl(createLocalFileLoadControl())
