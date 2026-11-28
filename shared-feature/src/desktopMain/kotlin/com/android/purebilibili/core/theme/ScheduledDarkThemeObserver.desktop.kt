package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.android.purebilibili.feature.settings.DarkThemeSchedule
import com.android.purebilibili.feature.settings.isScheduledDarkTheme
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
actual fun rememberScheduledDarkTheme(
    enabled: Boolean,
    schedule: DarkThemeSchedule,
): Boolean {
    if (!enabled) return false
    var minuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled, schedule) {
        while (true) {
            delay(30_000L)
            minuteTick += 1
        }
    }
    return remember(enabled, schedule, minuteTick) {
        val now = LocalTime.now()
        isScheduledDarkTheme(
            minuteOfDay = now.hour * 60 + now.minute,
            schedule = schedule,
        )
    }
}
