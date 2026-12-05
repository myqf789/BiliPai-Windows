package com.android.purebilibili.core.platform

/**
 * Multiplatform trace hook for transition diagnostics (android.os.Trace on Android, no-op on Desktop).
 */
expect object PlatformPerfTrace {
    fun isEnabled(): Boolean
    fun beginSection(name: String)
    fun endSection()
    fun setCounter(name: String, value: Long)
    fun monotonicNanos(): Long
    fun currentThreadName(): String
}

expect class PlatformAtomicLong(initial: Long = 0L) {
    fun incrementAndGet(): Long
    fun get(): Long
    fun set(value: Long)
    fun compareAndSet(expect: Long, update: Long): Boolean
}
