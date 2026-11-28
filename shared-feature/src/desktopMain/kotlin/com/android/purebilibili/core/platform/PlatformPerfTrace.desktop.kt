package com.android.purebilibili.core.platform

actual object PlatformPerfTrace {
    actual fun isEnabled(): Boolean = false
    actual fun beginSection(name: String) {}
    actual fun endSection() {}
    actual fun setCounter(name: String, value: Long) {}
    actual fun monotonicNanos(): Long = System.nanoTime()
    actual fun currentThreadName(): String = Thread.currentThread().name
}

actual class PlatformAtomicLong actual constructor(initial: Long) {
    private val delegate = java.util.concurrent.atomic.AtomicLong(initial)
    actual fun incrementAndGet(): Long = delegate.incrementAndGet()
    actual fun get(): Long = delegate.get()
}
