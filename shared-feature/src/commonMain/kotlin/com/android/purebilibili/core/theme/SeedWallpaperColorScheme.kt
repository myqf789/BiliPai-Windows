package com.android.purebilibili.core.theme

import androidx.compose.material3.ColorScheme
import com.android.purebilibili.core.platform.PlatformContext

expect fun readSeedWallpaperColorScheme(context: PlatformContext, isDark: Boolean): ColorScheme
