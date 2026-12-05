package com.android.purebilibili.core.store

import android.content.Context
import android.content.SharedPreferences
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext

private class AndroidStoreKeyValueEditor(
    private val delegate: SharedPreferences.Editor,
) : KeyValueEditor {
    override fun putString(key: String, value: String?): KeyValueEditor = apply {
        delegate.putString(key, value)
    }

    override fun putInt(key: String, value: Int): KeyValueEditor = apply {
        delegate.putInt(key, value)
    }

    override fun putFloat(key: String, value: Float): KeyValueEditor = apply {
        delegate.putFloat(key, value)
    }

    override fun putLong(key: String, value: Long): KeyValueEditor = apply {
        delegate.putLong(key, value)
    }

    override fun putBoolean(key: String, value: Boolean): KeyValueEditor = apply {
        delegate.putBoolean(key, value)
    }

    override fun putStringSet(key: String, values: Set<String>?): KeyValueEditor = apply {
        delegate.putStringSet(key, values)
    }

    override fun remove(key: String): KeyValueEditor = apply {
        delegate.remove(key)
    }

    override fun clear(): KeyValueEditor = apply {
        delegate.clear()
    }

    override fun apply() {
        delegate.apply()
    }

    override fun commit(): Boolean = delegate.commit()
}

private class AndroidPreferencesKeyValueStore(
    private val prefs: SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String, defValue: String?): String? = prefs.getString(key, defValue)
    override fun getInt(key: String, defValue: Int): Int = prefs.getInt(key, defValue)
    override fun getIntOrNull(key: String): Int? =
        if (prefs.contains(key)) prefs.all[key] as? Int else null
    override fun getFloat(key: String, defValue: Float): Float = prefs.getFloat(key, defValue)
    override fun getLong(key: String, defValue: Long): Long = prefs.getLong(key, defValue)
    override fun getBoolean(key: String, defValue: Boolean): Boolean = prefs.getBoolean(key, defValue)
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = prefs.getStringSet(key, defValues)
    override fun contains(key: String): Boolean = prefs.contains(key)
    override fun allKeys(): Set<String> = prefs.all.keys.toSet()
    override fun edit(): KeyValueEditor = AndroidStoreKeyValueEditor(prefs.edit())
}

actual object AppPreferencesStoreFactory {
    actual fun create(context: PlatformContext, name: String): KeyValueStore =
        AndroidPreferencesKeyValueStore(
            context.appScopeContext().getSharedPreferences(name, Context.MODE_PRIVATE),
        )
}
