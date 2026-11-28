package com.android.purebilibili.core.platform

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.MultiProcessDataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.InputStream
import java.io.OutputStream
import okio.buffer
import okio.sink
import okio.source

actual object AppPreferencesStoreFactory {
    private val stores = mutableMapOf<String, DataStore<Preferences>>()

    private val serializer = object : Serializer<Preferences> {
        override val defaultValue: Preferences = PreferencesSerializer.defaultValue
        override suspend fun readFrom(input: InputStream): Preferences =
            PreferencesSerializer.readFrom(input.source().buffer())
        override suspend fun writeTo(t: Preferences, output: OutputStream) {
            val sink = output.sink().buffer()
            PreferencesSerializer.writeTo(t, sink)
            sink.flush()
        }
    }

    @Synchronized
    actual fun get(
        context: PlatformContext,
        name: String,
        migrations: List<DataMigration<Preferences>>,
    ): DataStore<Preferences> {
        val file = context.appScopeContext().preferencesDataStoreFile(name)
        return stores.getOrPut(file.absolutePath) {
            val delegate = MultiProcessDataStoreFactory.create(
                serializer = serializer,
                migrations = migrations,
                produceFile = { file },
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
