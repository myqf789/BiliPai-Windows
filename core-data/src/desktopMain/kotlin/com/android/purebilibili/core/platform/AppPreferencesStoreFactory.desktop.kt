package com.android.purebilibili.core.platform

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toPath
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap

actual object AppPreferencesStoreFactory {
    private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    actual fun get(
        context: PlatformContext,
        name: String,
        migrations: List<DataMigration<Preferences>>,
    ): DataStore<Preferences> {
        val resolvedPath = Paths.get(AppPaths.configFile(context, "$name.preferences_pb"))
            .toAbsolutePath()
            .normalize()
            .toString()
        return stores.getOrPut(resolvedPath) {
            val delegate = PreferenceDataStoreFactory.createWithPath(
                migrations = migrations,
                scope = scope,
                produceFile = { resolvedPath.toPath() },
            )
            object : DataStore<Preferences> {
                override val data = delegate.data
                override suspend fun updateData(
                    transform: suspend (t: Preferences) -> Preferences,
                ): Preferences = delegate.updateData { transform(it).toPreferences() }
            }
        }
    }
}
