package com.android.purebilibili.core.platform

expect object MonotonicClock {
    fun elapsedRealtimeMs(): Long
    fun nanoTime(): Long
}

fun monotonicElapsedMs(): Long = MonotonicClock.elapsedRealtimeMs()

expect fun currentEpochMillis(): Long
