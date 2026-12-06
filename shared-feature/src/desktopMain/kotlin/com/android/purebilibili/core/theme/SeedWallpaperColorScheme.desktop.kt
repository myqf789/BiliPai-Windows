package com.android.purebilibili.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext

actual fun readSeedWallpaperColorScheme(context: PlatformContext, isDark: Boolean): ColorScheme {
    val seed = readSystemWallpaperSeed(context) ?: Color(0xFFFB7299)
    return createSeedColorScheme(
        seedColor = seed,
        isDark = isDark,
        style = SeedPaletteStyle.Standard,
    )
}
