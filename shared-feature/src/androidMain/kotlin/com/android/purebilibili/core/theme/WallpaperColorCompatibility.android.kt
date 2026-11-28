package com.android.purebilibili.core.theme

import android.app.WallpaperManager
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
private fun readWallpaperColors(context: Context): WallpaperColorCompatibility {
    val manager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        ?: return WallpaperColorCompatibility()
    val id = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
    val colors = runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
        ?: return WallpaperColorCompatibility(wallpaperId = id)
    val primary = colors.primaryColor.toArgb()
    val candidates = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
    val seed = if (Hct.fromInt(primary).chroma >= 12) primary else
        candidates.maxByOrNull { Hct.fromInt(it.toArgb()).chroma }?.toArgb() ?: primary
    val colorSource = runCatching {
        JSONObject(Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages") ?: "{}")
            .optString("android.theme.customization.color_source")
    }.getOrNull()
    val useFallback = shouldUseWallpaperColorFallback(
        seed, context.getColor(android.R.color.system_accent1_500), colorSource,
    )
    return WallpaperColorCompatibility(id, if (useFallback) Color(seed) else null, true)
}

/** UI owns cancellation. Wallpaper IPC runs off main; source changes discard old results.
 * This shared color input applies to glass on/off alike, without changing native layout. */
@Composable
actual fun rememberWallpaperColorCompatibility(enabled: Boolean, refreshToken: Int): State<WallpaperColorCompatibility> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    return produceState(WallpaperColorCompatibility(), context, lifecycleOwner, enabled, refreshToken) {
        if (!enabled || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
            latestWallpaperColorCompatibility = WallpaperColorCompatibility()
            value = WallpaperColorCompatibility()
            return@produceState
        }
        // Recheck IDs on EVERY resume, including returns inside the palette refresh throttle.
        // Unrelated settings writes must not trigger wallpaper service IPC.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            context.settingsDataStore.data
                .map { it[manualSeedKey] to it[manualWallpaperIdKey] }
                .distinctUntilChanged()
                .collectLatest { (manualSeed, savedId) ->
                    val resolved = withContext(Dispatchers.IO) {
                        val automatic = readWallpaperColors(context)
                        if (manualSeed != null && isManualWallpaperSeedCurrent(automatic.wallpaperId, savedId)) {
                            automatic.copy(seed = Color(manualSeed), manual = true)
                        } else automatic
                    }
                    latestWallpaperColorCompatibility = resolved
                    value = resolved
                }
        }
    }
}
