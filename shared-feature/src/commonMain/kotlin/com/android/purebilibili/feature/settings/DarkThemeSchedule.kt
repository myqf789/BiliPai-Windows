package com.android.purebilibili.feature.settings

/** Minutes in the device's current local day. Disabled by default; ordinary theme mode is retained. */
data class DarkThemeSchedule(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
)

fun isScheduledDarkTheme(schedule: DarkThemeSchedule, minuteOfDay: Int): Boolean {
    val start = schedule.startMinute.coerceIn(0, 1439)
    val end = schedule.endMinute.coerceIn(0, 1439)
    val now = minuteOfDay.coerceIn(0, 1439)
    if (!schedule.enabled || start == end) return false
    return if (start < end) now >= start && now < end else now >= start || now < end
}

fun formatThemeScheduleTime(minute: Int): String =
    "${(minute / 60).toString().padStart(2, '0')}:${(minute % 60).toString().padStart(2, '0')}"

fun normalizeDarkThemeSchedule(schedule: DarkThemeSchedule): DarkThemeSchedule {
    val start = schedule.startMinute.coerceIn(0, 1439)
    val end = schedule.endMinute.coerceIn(0, 1439)
    return if (start == end) DarkThemeSchedule() else schedule.copy(startMinute = start, endMinute = end)
}
