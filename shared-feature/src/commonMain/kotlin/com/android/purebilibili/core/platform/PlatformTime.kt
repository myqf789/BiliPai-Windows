package com.android.purebilibili.core.platform

/** Wall-clock compatibility helper backed by `:core-data`'s [currentEpochMillis]. */
object PlatformTime {
    fun currentTimeMillis(): Long = currentEpochMillis()
}
