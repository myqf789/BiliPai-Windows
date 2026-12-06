package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.android.purebilibili.core.platform.LocalPlatformContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun rememberWallpaperColorCompatibility(enabled: Boolean, refreshToken: Int): State<WallpaperColorCompatibility> {
    val context = LocalPlatformContext.current
    return produceState(initialValue = WallpaperColorCompatibility(), context, enabled, refreshToken) {
        if (!enabled) {
            latestWallpaperColorCompatibility = WallpaperColorCompatibility()
            value = WallpaperColorCompatibility()
            return@produceState
        }
        val seed = withContext(Dispatchers.IO) { readSystemWallpaperSeed(context) }
        val resolved = WallpaperColorCompatibility(
            wallpaperId = refreshToken,
            seed = seed,
            wallpaperColorsAvailable = seed != null,
            manual = false,
        )
        latestWallpaperColorCompatibility = resolved
        value = resolved
    }
}
