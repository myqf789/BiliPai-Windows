package com.android.purebilibili.core.platform

import android.os.SystemClock

actual object MonotonicClock {
    actual fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    actual fun nanoTime(): Long = System.nanoTime()
}
