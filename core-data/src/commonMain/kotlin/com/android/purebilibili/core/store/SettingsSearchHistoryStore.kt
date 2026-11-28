package com.android.purebilibili.core.store
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory

import com.android.purebilibili.core.platform.PlatformContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

fun updatedSettingsSearchHistory(history: List<String>, query: String): List<String> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return history
    return (listOf(keyword) + history.filterNot { it.equals(keyword, ignoreCase = true) }).take(20)
}

object SettingsSearchHistoryStore {
    private val key = stringPreferencesKey("settings_search_history")

    private fun decode(raw: String?): List<String> = runCatching {
        Json.decodeFromString<List<String>>(raw ?: "[]")
    }.getOrDefault(emptyList())

    fun observe(context: PlatformContext) = AppPreferencesStoreFactory.get(context, "settings_prefs").data.map { decode(it[key]) }

    suspend fun record(context: PlatformContext, query: String) {
        if (query.isBlank()) return
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit {
            it[key] = Json.encodeToString(updatedSettingsSearchHistory(decode(it[key]), query))
        }
    }

    suspend fun delete(context: PlatformContext, query: String) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit {
            it[key] = Json.encodeToString(decode(it[key]).filterNot { entry -> entry == query })
        }
    }

    suspend fun clear(context: PlatformContext) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { it.remove(key) }
    }
}
