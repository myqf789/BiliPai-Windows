package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import com.android.purebilibili.core.platform.KeyValueEditor
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

suspend fun editSettingsAndCommitPrefs(
    context: PlatformContext,
    name: String,
    editSettings: MutablePreferences.() -> Unit,
    editPrefs: KeyValueEditor.() -> Unit,
): Boolean = settingsCacheWriter.write(
    writeDataStore = {
        context.settingsDataStore.edit { preferences -> preferences.editSettings() }
    },
    writeCache = {
        withContext(Dispatchers.IO) {
            KeyValueStoreFactory.open(context, name).edit(commit = true, block = editPrefs)
            true
        }
    },
)

class SerializedSettingsCacheWriter {
    private val writeMutex = Mutex()

    suspend fun <T> write(
        writeDataStore: suspend () -> Unit,
        writeCache: suspend () -> T,
    ): T = writeMutex.withLock {
        withContext(NonCancellable) {
            writeDataStore()
            writeCache()
        }
    }
}

private val settingsCacheWriter = SerializedSettingsCacheWriter()
