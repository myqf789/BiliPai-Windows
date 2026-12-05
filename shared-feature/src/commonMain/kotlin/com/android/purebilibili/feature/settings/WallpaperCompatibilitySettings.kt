package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable

/** Explicit image fallback: never read a system default drawable as if it were the user's wallpaper. */
@Composable
expect internal fun WallpaperCompatibilitySettings()
