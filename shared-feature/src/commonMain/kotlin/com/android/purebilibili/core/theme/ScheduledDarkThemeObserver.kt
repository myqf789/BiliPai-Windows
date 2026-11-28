package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable
import com.android.purebilibili.feature.settings.DarkThemeSchedule

@Composable
expect fun rememberScheduledDarkTheme(
    enabled: Boolean,
    schedule: DarkThemeSchedule,
): Boolean
