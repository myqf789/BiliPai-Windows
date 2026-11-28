package com.android.purebilibili.core.platform

actual object MonotonicClock {
    actual fun elapsedRealtimeMs(): Long = System.nanoTime() / 1_000_000L
    actual fun nanoTime(): Long = System.nanoTime()
}
