package com.android.purebilibili.feature.video.playback.policy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.util.FormatUtils
import kotlinx.coroutines.delay

class PlayerAbLoopController(
    val state: VideoAbLoopState,
    val setPointA: () -> Unit,
    val setPointB: () -> Unit,
    val clear: () -> Unit,
)

@Composable
fun rememberPlayerAbLoopController(
    engine: BiliPlayerEngine?,
    identityKey: Any?,
    isScrubbingProvider: () -> Boolean = { false },
    fallbackIsPlaying: Boolean = false,
    fallbackPositionProvider: () -> Long = { 0L },
    fallbackDurationProvider: () -> Long = { 0L },
    onSeekTo: ((Long) -> Unit)? = null,
    onSeekedToA: (Long) -> Unit = {},
): PlayerAbLoopController {
    val context = LocalPlatformContext.current
    val latestIsScrubbing by rememberUpdatedState(isScrubbingProvider)
    val latestFallbackPos by rememberUpdatedState(fallbackPositionProvider)
    val latestFallbackDur by rememberUpdatedState(fallbackDurationProvider)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnSeekedToA by rememberUpdatedState(onSeekedToA)

    var abLoopState by remember(identityKey) { mutableStateOf(VideoAbLoopState()) }
    var engineIsPlaying by remember(engine, identityKey) { mutableStateOf(engine?.state?.value?.playing == true) }
    var lastStatus by remember(engine, identityKey) { mutableStateOf(engine?.state?.value?.status) }
    val effectiveIsPlaying = if (engine != null) engineIsPlaying else fallbackIsPlaying

    LaunchedEffect(engine, abLoopState, identityKey) {
        if (engine == null) return@LaunchedEffect
        engine.state.collect { snapshot ->
            engineIsPlaying = snapshot.playing
            val pointA = abLoopState.pointAMs
            if (snapshot.status == PlayerEngineStatus.ENDED &&
                lastStatus != PlayerEngineStatus.ENDED &&
                abLoopState.isActive &&
                pointA != null &&
                !latestIsScrubbing()
            ) {
                latestOnSeekTo?.invoke(pointA) ?: engine.seekTo(pointA)
                engine.play()
                latestOnSeekedToA(pointA)
            }
            lastStatus = snapshot.status
        }
    }

    LaunchedEffect(engine, abLoopState, effectiveIsPlaying, identityKey) {
        if (!abLoopState.isActive || !effectiveIsPlaying) return@LaunchedEffect
        val pointA = abLoopState.pointAMs ?: return@LaunchedEffect
        while (true) {
            val currentPos = engine?.state?.value?.positionMs ?: latestFallbackPos()
            val playingNow = engine?.state?.value?.playing ?: effectiveIsPlaying
            if (!latestIsScrubbing() &&
                playingNow &&
                abLoopState.shouldLoopBack(currentPos)
            ) {
                latestOnSeekTo?.invoke(pointA) ?: engine?.seekTo(pointA)
                latestOnSeekedToA(pointA)
            }
            delay(150L)
        }
    }

    val readPosition: () -> Long = {
        (engine?.state?.value?.positionMs ?: latestFallbackPos()).coerceAtLeast(0L)
    }
    val readDuration: () -> Long = {
        (engine?.state?.value?.durationMs?.takeIf { it > 0L } ?: latestFallbackDur()).coerceAtLeast(0L)
    }

    return PlayerAbLoopController(
        state = abLoopState,
        setPointA = {
            val pos = readPosition()
            val next = setAbLoopPointA(abLoopState, pos, readDuration())
            abLoopState = next
            PlatformToastBridge.show(context, "已设 A 点 ${formatAbLoopTime(next.pointAMs ?: pos)}")
        },
        setPointB = {
            val pos = readPosition()
            val next = setAbLoopPointB(abLoopState, pos, readDuration())
            if (next == abLoopState) {
                PlatformToastBridge.show(context, "A-B 区间需大于 0.5 秒")
            } else {
                abLoopState = next
                val start = next.pointAMs ?: 0L
                latestOnSeekTo?.invoke(start) ?: engine?.seekTo(start)
                latestOnSeekedToA(start)
                PlatformToastBridge.show(context, "A-B 循环已开启 ${formatAbLoopSummary(next)}")
            }
        },
        clear = {
            abLoopState = VideoAbLoopState()
            PlatformToastBridge.show(context, "已关闭 A-B 循环")
        },
    )
}

fun setAbLoopPointA(
    state: VideoAbLoopState,
    positionMs: Long,
    durationMs: Long,
): VideoAbLoopState {
    val clamped = clampAbLoopPosition(positionMs, durationMs)
    val nextB = state.pointBMs?.takeIf { it - clamped >= MIN_AB_LOOP_SPAN_MS }
    return VideoAbLoopState(pointAMs = clamped, pointBMs = nextB)
}

fun setAbLoopPointB(
    state: VideoAbLoopState,
    positionMs: Long,
    durationMs: Long,
): VideoAbLoopState {
    val clamped = clampAbLoopPosition(positionMs, durationMs)
    val start = state.pointAMs ?: 0L
    if (clamped - start >= MIN_AB_LOOP_SPAN_MS) {
        return VideoAbLoopState(pointAMs = start, pointBMs = clamped)
    }
    if (start - clamped >= MIN_AB_LOOP_SPAN_MS) {
        return VideoAbLoopState(pointAMs = clamped, pointBMs = start)
    }
    return state
}

fun formatAbLoopSummary(state: VideoAbLoopState): String {
    val a = state.pointAMs
    val b = state.pointBMs
    return when {
        a != null && b != null -> "${formatAbLoopTime(a)} - ${formatAbLoopTime(b)}"
        a != null -> "已设 A ${formatAbLoopTime(a)}"
        b != null -> "已设 B ${formatAbLoopTime(b)}"
        else -> "未开启"
    }
}

fun formatAbLoopTime(positionMs: Long): String =
    FormatUtils.formatDuration((positionMs.coerceAtLeast(0L) / 1000L).toInt())

private fun clampAbLoopPosition(positionMs: Long, durationMs: Long): Long {
    val safePos = positionMs.coerceAtLeast(0L)
    return if (durationMs > 0L) safePos.coerceAtMost(durationMs) else safePos
}
