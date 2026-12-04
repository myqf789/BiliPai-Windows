package com.android.purebilibili.feature.message.notification

import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.MultiProcessPreferences
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val PlatformContext.messageNotificationStateStore
    get() = MultiProcessPreferences.get(this, "message_notification_state")

actual object MessageNotificationStateStore {
    private val statesKey = stringPreferencesKey("states_json")
    private val lastCheckMid = longPreferencesKey("last_check_mid")
    private val lastCheckAt = longPreferencesKey("last_check_elapsed_ms")
    private val lastCheckBoot = longPreferencesKey("last_check_boot")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    actual suspend fun checkedRecently(context: PlatformContext, mid: Long): Boolean {
        val prefs = context.applicationContext.messageNotificationStateStore.data.first()
        val boot = Settings.Global.getInt(context.contentResolver, "boot_count", -1).toLong()
        return shouldSkipRecentNotificationCheck(
            mid, prefs[lastCheckMid], SystemClock.elapsedRealtime(), prefs[lastCheckAt],
            boot, prefs[lastCheckBoot],
        )
    }

    actual suspend fun markChecked(context: PlatformContext, mid: Long) {
        val boot = Settings.Global.getInt(context.contentResolver, "boot_count", -1).toLong()
        context.applicationContext.messageNotificationStateStore.edit {
            it[lastCheckMid] = mid
            it[lastCheckAt] = SystemClock.elapsedRealtime()
            it[lastCheckBoot] = boot
        }
    }

    private fun decode(raw: String?): Map<String, AccountNotificationState> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString<Map<String, AccountNotificationState>>(raw)
        } catch (_: SerializationException) {
            emptyMap()
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }

    actual suspend fun getState(context: PlatformContext, mid: Long): AccountNotificationState =
        decode(context.applicationContext.messageNotificationStateStore.data.first()[statesKey])[mid.toString()]
            ?: AccountNotificationState()

    actual suspend fun putState(context: PlatformContext, mid: Long, state: AccountNotificationState) {
        context.applicationContext.messageNotificationStateStore.edit { prefs ->
            prefs[statesKey] = json.encodeToString(decode(prefs[statesKey]) + (mid.toString() to state))
        }
    }

    actual suspend fun clearAll(context: PlatformContext) {
        context.applicationContext.messageNotificationStateStore.edit { it.clear() }
    }
}
