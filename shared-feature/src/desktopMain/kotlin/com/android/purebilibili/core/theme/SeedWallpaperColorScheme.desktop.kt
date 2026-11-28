package com.android.purebilibili.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext

actual fun readSeedWallpaperColorScheme(context: PlatformContext, isDark: Boolean): ColorScheme =
    createSeedColorScheme(seedColor = Color(0xFFFB7299), style = SeedPaletteStyle.Standard, isDark = isDark)
