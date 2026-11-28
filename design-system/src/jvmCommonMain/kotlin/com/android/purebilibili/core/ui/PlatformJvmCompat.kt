package com.android.purebilibili.core.ui

import java.util.WeakHashMap

internal actual class PlatformThreadLocal<T> actual constructor(
    private val initialValue: () -> T,
) {
    private val delegate = ThreadLocal.withInitial { initialValue() }

    actual fun get(): T = delegate.get()

    actual fun set(value: T) {
        delegate.set(value)
    }

    actual fun remove() {
        delegate.remove()
    }
}

internal actual fun <K : Any, V> createWeakIdentityMap(): MutableMap<K, V> = WeakHashMap()

internal actual fun currentMonotonicTimeNanos(): Long = System.nanoTime()
