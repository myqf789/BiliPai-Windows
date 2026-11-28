package com.android.purebilibili.core.ui

internal expect class PlatformThreadLocal<T>(initialValue: () -> T) {
    fun get(): T
    fun set(value: T)
    fun remove()
}

internal expect fun <K : Any, V> createWeakIdentityMap(): MutableMap<K, V>

internal expect fun currentMonotonicTimeNanos(): Long
