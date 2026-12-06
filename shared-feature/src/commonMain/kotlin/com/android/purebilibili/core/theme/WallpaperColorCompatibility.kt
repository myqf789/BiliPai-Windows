package com.android.purebilibili.core.theme

import com.android.purebilibili.core.platform.PlatformContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.core.store.settingsDataStore
import com.materialkolor.hct.Hct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min

data class WallpaperColorCompatibility(
    val wallpaperId: Int = -1,
    val seed: Color? = null,
    val wallpaperColorsAvailable: Boolean = false,
    val manual: Boolean = false,
)

val LocalWallpaperColorCompatibility = compositionLocalOf { WallpaperColorCompatibility() }

private val manualSeedKey = intPreferencesKey("wallpaper_compatibility_seed")
private val manualWallpaperIdKey = intPreferencesKey("wallpaper_compatibility_id")

fun isManualWallpaperSeedCurrent(currentId: Int, savedId: Int?): Boolean =
    currentId >= 0 && savedId == currentId

/** Notifications reuse the last completed read; never do wallpaper IPC on their main thread. */
@Volatile var latestWallpaperColorCompatibility = WallpaperColorCompatibility()
    internal set

/** A large hue mismatch is a compatibility heuristic, not proof that an overlay is stale.
 * Respect explicit preset palettes. Only wallpaper-selected palettes may use this fallback. */
fun shouldUseWallpaperColorFallback(
    wallpaperArgb: Int,
    systemArgb: Int,
    colorSource: String?,
): Boolean {
    if (colorSource != "home_wallpaper") return false
    val wallpaper = Hct.fromInt(wallpaperArgb)
    val system = Hct.fromInt(systemArgb)
    val distance = abs(wallpaper.hue - system.hue)
    return wallpaper.chroma >= 12 && system.chroma >= 12 &&
        min(distance, 360 - distance) > 60
}

@Composable
expect fun rememberWallpaperColorCompatibility(enabled: Boolean, refreshToken: Int): State<WallpaperColorCompatibility>

suspend fun saveManualWallpaperSeed(context: PlatformContext, argb: Int?, wallpaperId: Int = -1) {
    context.settingsDataStore.edit {
        if (argb == null) {
            it.remove(manualSeedKey)
            it.remove(manualWallpaperIdKey)
        } else {
            it[manualSeedKey] = argb
            it[manualWallpaperIdKey] = wallpaperId
        }
    }
}
