package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable

@Composable
actual internal fun WallpaperCompatibilitySettings() {
    SettingsPlatformHostBridge.wallpaperCompatibilitySettings?.invoke()
}
