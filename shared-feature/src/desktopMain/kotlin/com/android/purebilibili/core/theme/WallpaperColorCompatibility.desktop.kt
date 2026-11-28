package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

@Composable
actual fun rememberWallpaperColorCompatibility(enabled: Boolean, refreshToken: Int): State<WallpaperColorCompatibility> =
    remember { mutableStateOf(WallpaperColorCompatibility()) }
