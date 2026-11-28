package com.android.purebilibili.core.platform

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

expect object AppPreferencesStoreFactory {
    fun get(
        context: PlatformContext,
        name: String,
        migrations: List<DataMigration<Preferences>> = emptyList(),
    ): DataStore<Preferences>
}
