package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.first

data class DownloadPreferences(
    val rememberSelection: Boolean = false,
    val quality: Int? = null,
    val includeDanmaku: Boolean = true,
    val includeSubtitle: Boolean = true,
)

object DownloadPreferencesStore {
    private val rememberKey = booleanPreferencesKey("download_remember_selection")
    private val qualityKey = intPreferencesKey("download_preferred_quality")
    private val danmakuKey = booleanPreferencesKey("download_include_danmaku")
    private val subtitleKey = booleanPreferencesKey("download_include_subtitle")

    suspend fun read(context: PlatformContext): DownloadPreferences {
        val preferences = AppPreferencesStoreFactory.get(context, "settings_prefs").data.first()
        return DownloadPreferences(
            rememberSelection = preferences[rememberKey] ?: false,
            quality = preferences[qualityKey],
            includeDanmaku = preferences[danmakuKey] ?: true,
            includeSubtitle = preferences[subtitleKey] ?: true,
        )
    }

    suspend fun save(context: PlatformContext, selection: DownloadPreferences) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { preferences ->
            preferences[rememberKey] = selection.rememberSelection
            if (selection.rememberSelection) {
                preferences[qualityKey] = requireNotNull(selection.quality)
                preferences[danmakuKey] = selection.includeDanmaku
                preferences[subtitleKey] = selection.includeSubtitle
            } else {
                preferences.remove(qualityKey)
                preferences.remove(danmakuKey)
                preferences.remove(subtitleKey)
            }
        }
    }
}
