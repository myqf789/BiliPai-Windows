package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

object ProcessMemoryOverlayPreferences {
    private val enabledKey = booleanPreferencesKey("diagnostics_process_memory_overlay")

    fun observeEnabled(context: PlatformContext) = AppPreferencesStoreFactory.get(context, "settings_prefs").data
        .map { it[enabledKey] ?: false }
        .distinctUntilChanged()

    suspend fun setEnabled(context: PlatformContext, enabled: Boolean) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { it[enabledKey] = enabled }
    }
}
