package com.android.purebilibili.core.platform

import android.os.Build
import android.os.Trace

actual object PlatformPerfTrace {
    actual fun isEnabled(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled()

    actual fun beginSection(name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.beginSection(name)
        }
    }

    actual fun endSection() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.endSection()
        }
    }

    actual fun setCounter(name: String, value: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.setCounter(name, value)
        }
    }

    actual fun monotonicNanos(): Long = System.nanoTime()

    actual fun currentThreadName(): String = Thread.currentThread().name
}

actual class PlatformAtomicLong actual constructor(initial: Long) {
    private val delegate = java.util.concurrent.atomic.AtomicLong(initial)
    actual fun incrementAndGet(): Long = delegate.incrementAndGet()
    actual fun get(): Long = delegate.get()
    actual fun set(value: Long) = delegate.set(value)
    actual fun compareAndSet(expect: Long, update: Long): Boolean = delegate.compareAndSet(expect, update)
}
