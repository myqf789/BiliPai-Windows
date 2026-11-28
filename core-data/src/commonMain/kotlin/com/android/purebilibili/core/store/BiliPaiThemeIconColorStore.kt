package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val customIconColorKey = intPreferencesKey("bilipai_theme_icon_custom_color")
private val customIconBackgroundKey = intPreferencesKey("bilipai_theme_icon_background")
private const val CUSTOM_COLOR_CACHE = "theme_icon_custom_color"
private const val BACKGROUND_CACHE = "theme_icon_background"

/** null 前景跟随应用主色，null 背景自动匹配明暗。 */
data class BiliPaiIconColorSettings(val foreground: Int? = null, val background: Int? = null)

fun getBiliPaiIconColorSettings(context: PlatformContext): Flow<BiliPaiIconColorSettings> =
    AppPreferencesStoreFactory.get(context, "settings_prefs").data.map {
        BiliPaiIconColorSettings(it[customIconColorKey], it[customIconBackgroundKey])
    }

fun getBiliPaiIconColorSettingsSync(context: PlatformContext): BiliPaiIconColorSettings {
    val store = KeyValueStoreFactory.open(context, "app_icon_cache")
    return BiliPaiIconColorSettings(store.getIntOrNull(CUSTOM_COLOR_CACHE), store.getIntOrNull(BACKGROUND_CACHE))
}

suspend fun setBiliPaiIconColorSettings(context: PlatformContext, colors: BiliPaiIconColorSettings) {
    AppPreferencesStoreFactory.get(context, "settings_prefs").edit { preferences ->
        if (colors.foreground == null) preferences.remove(customIconColorKey) else preferences[customIconColorKey] = colors.foreground
        if (colors.background == null) preferences.remove(customIconBackgroundKey) else preferences[customIconBackgroundKey] = colors.background
    }
    withContext(Dispatchers.IO) {
        val editor = KeyValueStoreFactory.open(context, "app_icon_cache").edit()
        if (colors.foreground == null) editor.remove(CUSTOM_COLOR_CACHE) else editor.putInt(CUSTOM_COLOR_CACHE, colors.foreground)
        if (colors.background == null) editor.remove(BACKGROUND_CACHE) else editor.putInt(BACKGROUND_CACHE, colors.background)
        check(editor.commit())
    }
}
