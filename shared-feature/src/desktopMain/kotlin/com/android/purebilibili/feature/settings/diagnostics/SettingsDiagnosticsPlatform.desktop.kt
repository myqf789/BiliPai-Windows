package com.android.purebilibili.feature.settings

import java.lang.management.BufferPoolMXBean
import java.lang.management.ManagementFactory

internal actual fun samplePlatformProcessMemorySnapshot(): SettingsProcessMemorySnapshot {
    val memoryBean = ManagementFactory.getMemoryMXBean()
    val heapKiB = (memoryBean.heapMemoryUsage.used.coerceAtLeast(0L) / 1024L).toInt()

    var directKiB = 0L
    runCatching {
        ManagementFactory.getPlatformMXBeans(BufferPoolMXBean::class.java).forEach { pool ->
            directKiB += pool.memoryUsed.coerceAtLeast(0L) / 1024L
        }
    }

    var codeKiB = 0L
    var metaspaceKiB = 0L
    runCatching {
        ManagementFactory.getMemoryPoolMXBeans().forEach { pool ->
            val usedKiB = pool.usage.used.coerceAtLeast(0L) / 1024L
            val name = pool.name.lowercase()
            when {
                "code" in name -> codeKiB += usedKiB
                "metaspace" in name || "compressed" in name -> metaspaceKiB += usedKiB
            }
        }
    }

    val threadCount = runCatching { ManagementFactory.getThreadMXBean().threadCount }.getOrDefault(0)
    // Conservative 512 KiB stack estimate per live JVM thread when OS doesn't expose per-thread RSS.
    val stackKiB = (threadCount * 512).coerceAtLeast(0)
    val nativeHeapKiB = directKiB.toInt().coerceAtLeast(0)
    val codeInt = codeKiB.toInt().coerceAtLeast(0)
    val privateOtherKiB = metaspaceKiB.toInt().coerceAtLeast(0)
    val nonHeapCommittedKiB = (memoryBean.nonHeapMemoryUsage.committed.coerceAtLeast(0L) / 1024L).toInt()
    val systemKiB = (nonHeapCommittedKiB - codeInt - privateOtherKiB).coerceAtLeast(0)
    val graphicsKiB = 0

    val breakdown = mapOf(
        SettingsProcessMemoryCategory.JAVA_HEAP to heapKiB,
        SettingsProcessMemoryCategory.NATIVE_HEAP to nativeHeapKiB,
        SettingsProcessMemoryCategory.CODE to codeInt,
        SettingsProcessMemoryCategory.STACK to stackKiB,
        SettingsProcessMemoryCategory.GRAPHICS to graphicsKiB,
        SettingsProcessMemoryCategory.PRIVATE_OTHER to privateOtherKiB,
        SettingsProcessMemoryCategory.SYSTEM to systemKiB,
    )
    val totalPss = breakdown.values.filterNotNull().sum()
    val rssKiB = runCatching {
        val runtime = Runtime.getRuntime()
        ((runtime.totalMemory() + nonHeapCommittedKiB * 1024L) / 1024L).toInt()
    }.getOrDefault(totalPss)

    return SettingsProcessMemorySnapshot(
        pssKiB = totalPss,
        rssKiB = rssKiB,
        swapKiB = null,
        breakdownKiB = breakdown,
    )
}
