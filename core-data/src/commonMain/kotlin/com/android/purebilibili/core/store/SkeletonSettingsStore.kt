package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.map

object SkeletonSettingsStore {
    val breathingKey = booleanPreferencesKey("skeleton_breathing_enabled")

    fun breathingEnabled(context: PlatformContext) = AppPreferencesStoreFactory.get(context, "settings_prefs").data.map {
        it[breathingKey] ?: false
    }

    suspend fun setBreathingEnabled(context: PlatformContext, enabled: Boolean) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { it[breathingKey] = enabled }
    }
}
