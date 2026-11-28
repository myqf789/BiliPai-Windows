package com.android.purebilibili.core.platform

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class DesktopKeyValueSnapshot(
    val strings: Map<String, String> = emptyMap(),
    val ints: Map<String, Int> = emptyMap(),
    val floats: Map<String, Float> = emptyMap(),
    val longs: Map<String, Long> = emptyMap(),
    val booleans: Map<String, Boolean> = emptyMap(),
    val stringSets: Map<String, Set<String>> = emptyMap(),
)

private class DesktopKeyValueStore(
    private val filePath: Path,
) : KeyValueStore {
    private val lock = Any()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var strings = mutableMapOf<String, String>()
    private var ints = mutableMapOf<String, Int>()
    private var floats = mutableMapOf<String, Float>()
    private var longs = mutableMapOf<String, Long>()
    private var booleans = mutableMapOf<String, Boolean>()
    private var stringSets = mutableMapOf<String, Set<String>>()

    init {
        loadFromDisk()
    }

    override fun getString(key: String, defValue: String?): String? = synchronized(lock) {
        strings[key] ?: defValue
    }

    override fun getInt(key: String, defValue: Int): Int = synchronized(lock) {
        ints[key] ?: defValue
    }

    override fun getIntOrNull(key: String): Int? = synchronized(lock) {
        ints[key]
    }

    override fun getFloat(key: String, defValue: Float): Float = synchronized(lock) {
        floats[key] ?: defValue
    }

    override fun getLong(key: String, defValue: Long): Long = synchronized(lock) {
        longs[key] ?: defValue
    }

    override fun getBoolean(key: String, defValue: Boolean): Boolean = synchronized(lock) {
        booleans[key] ?: defValue
    }

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = synchronized(lock) {
        stringSets[key]?.toSet() ?: defValues
    }

    override fun contains(key: String): Boolean = synchronized(lock) {
        key in strings || key in ints || key in floats || key in longs || key in booleans || key in stringSets
    }

    override fun edit(): KeyValueEditor = Editor()

    private fun loadFromDisk() {
        synchronized(lock) {
            if (!Files.isRegularFile(filePath)) return
            runCatching {
                val raw = Files.readString(filePath, Charsets.UTF_8)
                if (raw.isBlank()) return
                val snapshot = json.decodeFromString<DesktopKeyValueSnapshot>(raw)
                strings = snapshot.strings.toMutableMap()
                ints = snapshot.ints.toMutableMap()
                floats = snapshot.floats.toMutableMap()
                longs = snapshot.longs.toMutableMap()
                booleans = snapshot.booleans.toMutableMap()
                stringSets = snapshot.stringSets.mapValues { it.value.toSet() }.toMutableMap()
            }.onFailure { error ->
                PlatformLog.w("KeyValueStore", "Failed to load $filePath: ${error.message}")
            }
        }
    }

    private fun persistLocked(): Boolean = runCatching {
        filePath.parent?.let { Files.createDirectories(it) }
        val payload = json.encodeToString(
            DesktopKeyValueSnapshot(
                strings = strings.toMap(),
                ints = ints.toMap(),
                floats = floats.toMap(),
                longs = longs.toMap(),
                booleans = booleans.toMap(),
                stringSets = stringSets.mapValues { it.value.toSet() },
            ),
        )
        val tmp = Files.createTempFile(filePath.parent, filePath.fileName.toString(), ".tmp")
        try {
            Files.writeString(tmp, payload, Charsets.UTF_8)
            try {
                Files.move(tmp, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp, filePath, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(tmp)
        }
        true
    }.getOrElse { error ->
        PlatformLog.e("KeyValueStore", "Failed to persist $filePath", error)
        false
    }

    private inner class Editor : KeyValueEditor {
        private val ops = mutableListOf<() -> Unit>()

        override fun putString(key: String, value: String?): KeyValueEditor = apply {
            ops += {
                if (value == null) strings.remove(key) else strings[key] = value
            }
        }

        override fun putInt(key: String, value: Int): KeyValueEditor = apply {
            ops += { ints[key] = value }
        }

        override fun putFloat(key: String, value: Float): KeyValueEditor = apply {
            ops += { floats[key] = value }
        }

        override fun putLong(key: String, value: Long): KeyValueEditor = apply {
            ops += { longs[key] = value }
        }

        override fun putBoolean(key: String, value: Boolean): KeyValueEditor = apply {
            ops += { booleans[key] = value }
        }

        override fun putStringSet(key: String, values: Set<String>?): KeyValueEditor = apply {
            ops += {
                if (values == null) stringSets.remove(key) else stringSets[key] = values.toSet()
            }
        }

        override fun remove(key: String): KeyValueEditor = apply {
            ops += {
                strings.remove(key)
                ints.remove(key)
                floats.remove(key)
                longs.remove(key)
                booleans.remove(key)
                stringSets.remove(key)
            }
        }

        override fun apply() {
            commit()
        }

        override fun commit(): Boolean = synchronized(lock) {
            ops.forEach { it() }
            persistLocked()
        }
    }
}

actual object KeyValueStoreFactory {
    private val stores = ConcurrentHashMap<String, DesktopKeyValueStore>()

    actual fun open(context: PlatformContext, name: String): KeyValueStore {
        val filePath = Paths.get(AppPaths.configFile(context, "$name.kv.json")).toAbsolutePath().normalize()
        return stores.getOrPut(filePath.toString()) { DesktopKeyValueStore(filePath) }
    }
}
