package com.android.purebilibili.core.store

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory
import com.android.purebilibili.core.platform.PlatformContext

/** One instance per file in each process; all readers of these files use this factory. */
object MultiProcessPreferences {
    fun get(
        context: PlatformContext,
        name: String,
        migrations: List<DataMigration<Preferences>> = emptyList(),
    ): DataStore<Preferences> = AppPreferencesStoreFactory.get(context, name, migrations)
}
