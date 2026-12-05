package com.android.purebilibili.core.platform

/**
 * Shared KMP helpers backed by `jvmCommonMain` implementations so `commonMain` stays free of `java.*` imports.
 */
expect fun platformRandomUuid(): String

expect fun platformNameUuid(input: String): String

expect class PlatformWeakReference<T : Any>(value: T) {
    fun get(): T?
}

expect fun formatEpochMillis(
    epochMillis: Long,
    pattern: String,
    rootLocale: Boolean = false,
): String

expect fun formatEpochSeconds(
    epochSeconds: Long,
    pattern: String,
    rootLocale: Boolean = false,
): String

expect fun formatChatMessageEpochSeconds(epochSeconds: Long): String

expect fun currentLocalMinuteOfDay(): Int

expect fun sleepMillisInterruptibly(
    millis: Long,
    onInterrupted: () -> Unit = {},
)

expect fun validateRegexPattern(pattern: String): String?

expect class PlatformAtomicInt(initial: Int = 0) {
    fun get(): Int
    fun set(value: Int)
    fun incrementAndGet(): Int
    fun getAndSet(value: Int): Int
}

expect fun <T> createConcurrentMutableSet(): MutableSet<T>

expect fun platformClassName(instance: Any): String

expect fun platformIdentityHashCode(instance: Any): Int

expect fun isPlatformDebugLoggable(tag: String): Boolean
