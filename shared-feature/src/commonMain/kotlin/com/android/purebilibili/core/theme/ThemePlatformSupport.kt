package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable

@Composable
expect fun rememberSystemWallpaperRefreshToken(dynamicColorActive: Boolean): Int

@Composable
expect fun PlatformSystemBarsAppearanceEffect(lightBars: Boolean)
