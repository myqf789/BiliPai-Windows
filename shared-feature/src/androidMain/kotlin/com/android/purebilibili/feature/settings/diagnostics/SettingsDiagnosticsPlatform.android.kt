package com.android.purebilibili.feature.settings

import android.os.Debug
import java.io.File
import java.io.IOException

internal actual fun samplePlatformProcessMemorySnapshot(): SettingsProcessMemorySnapshot {
    val memory = Debug.MemoryInfo()
    Debug.getMemoryInfo(memory)
    val statByCategory = mapOf(
        SettingsProcessMemoryCategory.JAVA_HEAP to "summary.java-heap",
        SettingsProcessMemoryCategory.NATIVE_HEAP to "summary.native-heap",
        SettingsProcessMemoryCategory.CODE to "summary.code",
        SettingsProcessMemoryCategory.STACK to "summary.stack",
        SettingsProcessMemoryCategory.GRAPHICS to "summary.graphics",
        SettingsProcessMemoryCategory.PRIVATE_OTHER to "summary.private-other",
        SettingsProcessMemoryCategory.SYSTEM to "summary.system",
    )
    return SettingsProcessMemorySnapshot(
        pssKiB = memory.totalPss,
        rssKiB = readAndroidResidentMemoryKiB(),
        swapKiB = memory.getMemoryStat("summary.total-swap")?.toIntOrNull(),
        breakdownKiB = statByCategory.mapValues { (_, stat) ->
            memory.getMemoryStat(stat)?.toIntOrNull()
        },
    )
}

private fun readAndroidResidentMemoryKiB(): Int? = try {
    File("/proc/self/status").useLines { lines ->
        lines.firstOrNull { it.startsWith("VmRSS:") }
            ?.substringAfter(':')?.trimStart()?.substringBefore(' ')?.toIntOrNull()
    }
} catch (_: IOException) {
    null
}
