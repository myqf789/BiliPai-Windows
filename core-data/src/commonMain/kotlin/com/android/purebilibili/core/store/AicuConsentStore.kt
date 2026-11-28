package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.first

interface AicuConsentStore {
    suspend fun acceptedVersion(): Int
    suspend fun accept(version: Int)
}

class DataStoreAicuConsentStore(context: PlatformContext) : AicuConsentStore {
    private val appContext = context
    private val key = intPreferencesKey("aicu_disclaimer_accepted_version")
    override suspend fun acceptedVersion(): Int =
        AppPreferencesStoreFactory.get(appContext, "settings_prefs").data.first()[key] ?: 0
    override suspend fun accept(version: Int) {
        AppPreferencesStoreFactory.get(appContext, "settings_prefs").edit { it[key] = version }
    }
}
