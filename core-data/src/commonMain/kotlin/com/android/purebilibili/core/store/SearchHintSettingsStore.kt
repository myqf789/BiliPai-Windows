package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.map

object SearchHintSettingsStore {
    private val enabledKey = booleanPreferencesKey("search_default_hint_enabled")
    fun isEnabled(context: PlatformContext) = AppPreferencesStoreFactory.get(context, "settings_prefs").data.map { it[enabledKey] ?: true }
    suspend fun setEnabled(context: PlatformContext, enabled: Boolean) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { it[enabledKey] = enabled }
    }
}
