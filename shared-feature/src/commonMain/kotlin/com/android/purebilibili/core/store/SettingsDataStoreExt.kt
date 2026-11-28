package com.android.purebilibili.core.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory
import com.android.purebilibili.core.platform.PlatformContext

/**
 * Shared KMP DataStore accessor replacing the legacy Android-only `preferencesDataStore` delegate.
 * On Android [PlatformContext] is `android.content.Context`, so all existing `context.settingsDataStore`
 * callers compile unchanged.
 */
val PlatformContext.settingsDataStore: DataStore<Preferences>
    get() = AppPreferencesStoreFactory.get(this, "settings_prefs")
