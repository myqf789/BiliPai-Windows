package com.android.purebilibili.feature.video.player

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.theme.createBiliPaiStyleColorScheme
import com.android.purebilibili.core.theme.createSeedColorScheme
import com.android.purebilibili.core.theme.resolveAppThemeEndpointPalette
import com.android.purebilibili.core.theme.resolveLiquidControlAccentColor
import com.android.purebilibili.core.theme.resolveMd3ThemeSeedColor
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.Md3ColorSource

/** A notification is a primary playback accent, independent of native component palette tones. */
fun resolvePlaybackNotificationAccentColor(
    settings: AppThemeSettings,
    darkTheme: Boolean,
    wallpaperAccent: Color? = null,
    wallpaperSeed: Color? = null,
): Color {
    val seed = resolveMd3ThemeSeedColor(
        settings.md3ColorSource, settings.md3CustomColorHex, settings.themeColorIndex, wallpaperSeed,
    )
    if (settings.seedPaletteStyle.enabled) {
        val pureBlack = darkTheme && settings.darkThemeStyle == DarkThemeStyle.AMOLED
        if (settings.md3ColorSource == Md3ColorSource.FOLLOW_WALLPAPER && wallpaperAccent != null) {
            // Wallpaper input has already received the selected dark-mode adjustment.
            return wallpaperAccent
        }
        val scheme = createSeedColorScheme(seed, darkTheme, settings.seedPaletteStyle, pureBlack, settings.colorSpec)
        return resolveAppThemeEndpointPalette(
            base = scheme,
            uiStyle = settings.uiStyle,
            source = settings.md3ColorSource,
            darkTheme = darkTheme,
            amoledDarkTheme = pureBlack,
            wallpaperOverrides = settings.wallpaperPaletteOverrides,
            preserveGeneratedPalette = true,
        ).material.primary
    }
    if (settings.md3ColorSource == Md3ColorSource.WALLPAPER_RETONED) {
        val amoled = darkTheme && settings.darkThemeStyle == DarkThemeStyle.AMOLED
        val scheme = createBiliPaiStyleColorScheme(
            seedColor = seed,
            darkTheme = darkTheme,
            amoledDarkTheme = amoled,
            paletteStyle = settings.colorStyle,
            colorSpec = settings.colorSpec,
            uiStyle = settings.uiStyle,
            colorContrast = settings.colorContrast,
        )
        return resolveAppThemeEndpointPalette(
            base = scheme,
            uiStyle = settings.uiStyle,
            source = settings.md3ColorSource,
            darkTheme = darkTheme,
            amoledDarkTheme = amoled,
            wallpaperOverrides = settings.wallpaperPaletteOverrides,
        ).liquidAccent
    }
    return resolveLiquidControlAccentColor(
        source = settings.md3ColorSource,
        customSeed = seed,
        generatedAccent = wallpaperAccent ?: seed,
        roleOverridesEnabled = settings.themeRoleOverrides.enabled && settings.md3ColorSource == Md3ColorSource.CUSTOM,
        roleControlHex = if (darkTheme) settings.themeRoleOverrides.dark.controlAccentHex
            else settings.themeRoleOverrides.light.controlAccentHex,
    )
}
