package com.android.purebilibili.core.store

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.KeyValueEditor as PlatformKeyValueEditor
import com.android.purebilibili.core.platform.KeyValueStore as PlatformKeyValueStore
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class DesktopStoreSnapshotKeys(
    val strings: Map<String, String> = emptyMap(),
    val ints: Map<String, Int> = emptyMap(),
    val floats: Map<String, Float> = emptyMap(),
    val longs: Map<String, Long> = emptyMap(),
    val booleans: Map<String, Boolean> = emptyMap(),
    val stringSets: Map<String, Set<String>> = emptyMap(),
)

private class DesktopPreferencesKeyValueStore(
    private val delegate: PlatformKeyValueStore,
    private val snapshotPath: Path,
) : KeyValueStore {
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    private val knownKeys = mutableSetOf<String>()

    init {
        loadInitialKeys()
    }

    private fun loadInitialKeys() {
        synchronized(lock) {
            if (!Files.isRegularFile(snapshotPath)) return
            runCatching {
                val raw = Files.readString(snapshotPath, Charsets.UTF_8)
                if (raw.isBlank()) return
                val snapshot = json.decodeFromString<DesktopStoreSnapshotKeys>(raw)
                knownKeys += snapshot.strings.keys
                knownKeys += snapshot.ints.keys
                knownKeys += snapshot.floats.keys
                knownKeys += snapshot.longs.keys
                knownKeys += snapshot.booleans.keys
                knownKeys += snapshot.stringSets.keys
            }
        }
    }

    override fun getString(key: String, defValue: String?): String? = delegate.getString(key, defValue)
    override fun getInt(key: String, defValue: Int): Int = delegate.getInt(key, defValue)
    override fun getIntOrNull(key: String): Int? = delegate.getIntOrNull(key)
    override fun getFloat(key: String, defValue: Float): Float = delegate.getFloat(key, defValue)
    override fun getLong(key: String, defValue: Long): Long = delegate.getLong(key, defValue)
    override fun getBoolean(key: String, defValue: Boolean): Boolean = delegate.getBoolean(key, defValue)
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = delegate.getStringSet(key, defValues)
    override fun contains(key: String): Boolean = delegate.contains(key)
    override fun allKeys(): Set<String> = synchronized(lock) { knownKeys.toSet() }
    override fun edit(): KeyValueEditor = Editor(delegate.edit())

    private inner class Editor(
        private val delegateEditor: PlatformKeyValueEditor,
    ) : KeyValueEditor {
        private var cleared = false
        private val addedKeys = mutableSetOf<String>()
        private val removedKeys = mutableSetOf<String>()

        override fun putString(key: String, value: String?): KeyValueEditor = apply {
            delegateEditor.putString(key, value)
            if (value == null) {
                addedKeys.remove(key)
                removedKeys.add(key)
            } else {
                removedKeys.remove(key)
                addedKeys.add(key)
            }
        }

        override fun putInt(key: String, value: Int): KeyValueEditor = apply {
            delegateEditor.putInt(key, value)
            removedKeys.remove(key)
            addedKeys.add(key)
        }

        override fun putFloat(key: String, value: Float): KeyValueEditor = apply {
            delegateEditor.putFloat(key, value)
            removedKeys.remove(key)
            addedKeys.add(key)
        }

        override fun putLong(key: String, value: Long): KeyValueEditor = apply {
            delegateEditor.putLong(key, value)
            removedKeys.remove(key)
            addedKeys.add(key)
        }

        override fun putBoolean(key: String, value: Boolean): KeyValueEditor = apply {
            delegateEditor.putBoolean(key, value)
            removedKeys.remove(key)
            addedKeys.add(key)
        }

        override fun putStringSet(key: String, values: Set<String>?): KeyValueEditor = apply {
            delegateEditor.putStringSet(key, values)
            if (values == null) {
                addedKeys.remove(key)
                removedKeys.add(key)
            } else {
                removedKeys.remove(key)
                addedKeys.add(key)
            }
        }

        override fun remove(key: String): KeyValueEditor = apply {
            delegateEditor.remove(key)
            addedKeys.remove(key)
            removedKeys.add(key)
        }

        override fun clear(): KeyValueEditor = apply {
            val keysToRemove = synchronized(lock) { (knownKeys + addedKeys).toList() }
            keysToRemove.forEach { delegateEditor.remove(it) }
            cleared = true
            addedKeys.clear()
            removedKeys.clear()
        }

        private fun syncKnownKeys() {
            synchronized(lock) {
                if (cleared) knownKeys.clear()
                knownKeys.removeAll(removedKeys)
                knownKeys.addAll(addedKeys)
            }
        }

        override fun apply() {
            delegateEditor.apply()
            syncKnownKeys()
        }

        override fun commit(): Boolean {
            val ok = delegateEditor.commit()
            if (ok) syncKnownKeys()
            return ok
        }
    }
}

actual object AppPreferencesStoreFactory {
    private val stores = ConcurrentHashMap<String, DesktopPreferencesKeyValueStore>()

    actual fun create(context: PlatformContext, name: String): KeyValueStore {
        val snapshotPath = Paths.get(AppPaths.configFile(context, "$name.kv.json")).toAbsolutePath().normalize()
        return stores.getOrPut(snapshotPath.toString()) {
            DesktopPreferencesKeyValueStore(
                delegate = KeyValueStoreFactory.open(context, name),
                snapshotPath = snapshotPath,
            )
        }
    }
}
