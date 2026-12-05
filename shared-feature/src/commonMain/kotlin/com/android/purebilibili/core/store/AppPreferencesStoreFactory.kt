package com.android.purebilibili.core.store

import com.android.purebilibili.core.platform.PlatformContext

interface KeyValueEditor {
    fun putString(key: String, value: String?): KeyValueEditor
    fun putInt(key: String, value: Int): KeyValueEditor
    fun putFloat(key: String, value: Float): KeyValueEditor
    fun putLong(key: String, value: Long): KeyValueEditor
    fun putBoolean(key: String, value: Boolean): KeyValueEditor
    fun putStringSet(key: String, values: Set<String>?): KeyValueEditor
    fun remove(key: String): KeyValueEditor
    fun clear(): KeyValueEditor
    fun apply()
    fun commit(): Boolean
}

interface KeyValueStore {
    fun getString(key: String, defValue: String? = null): String?
    fun getInt(key: String, defValue: Int = 0): Int
    fun getIntOrNull(key: String): Int?
    fun getFloat(key: String, defValue: Float = 0f): Float
    fun getLong(key: String, defValue: Long = 0L): Long
    fun getBoolean(key: String, defValue: Boolean = false): Boolean
    fun getStringSet(key: String, defValues: Set<String>? = null): Set<String>?
    fun contains(key: String): Boolean
    fun allKeys(): Set<String>
    fun edit(): KeyValueEditor
}

inline fun KeyValueStore.edit(commit: Boolean = false, block: KeyValueEditor.() -> Unit) {
    val editor = edit()
    editor.block()
    if (commit) {
        editor.commit()
    } else {
        editor.apply()
    }
}

expect object AppPreferencesStoreFactory {
    fun create(context: PlatformContext, name: String): KeyValueStore
}
