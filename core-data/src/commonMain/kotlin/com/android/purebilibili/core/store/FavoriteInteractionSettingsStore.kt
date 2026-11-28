package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

const val DEFAULT_FAVORITE_QUICK_SAVE_DEFAULT_FOLDER = false

object FavoriteInteractionSettingsStore {
    private val quickSaveDefaultFolderKey =
        booleanPreferencesKey("favorite_quick_save_default_folder")

    fun getQuickSaveDefaultFolder(context: PlatformContext): Flow<Boolean> =
        AppPreferencesStoreFactory.get(context, "settings_prefs").data.map { preferences ->
            preferences[quickSaveDefaultFolderKey] ?: DEFAULT_FAVORITE_QUICK_SAVE_DEFAULT_FOLDER
        }

    suspend fun setQuickSaveDefaultFolder(context: PlatformContext, enabled: Boolean) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { preferences ->
            preferences[quickSaveDefaultFolderKey] = enabled
        }
    }
}
