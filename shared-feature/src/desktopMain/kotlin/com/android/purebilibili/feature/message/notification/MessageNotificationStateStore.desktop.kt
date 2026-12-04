package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.core.store.AppPreferencesStoreFactory
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

actual object MessageNotificationStateStore {
    private const val STORE_NAME = "message_notification_state"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun store(context: PlatformContext) = AppPreferencesStoreFactory.create(context, STORE_NAME)

    actual suspend fun checkedRecently(context: PlatformContext, mid: Long): Boolean {
        val kv = store(context)
        val savedMid = kv.getLong("last_check_mid", 0L).takeIf { kv.contains("last_check_mid") }
        val savedAt = kv.getLong("last_check_elapsed_ms", 0L).takeIf { kv.contains("last_check_elapsed_ms") }
        val savedBoot = kv.getLong("last_check_boot", 0L).takeIf { kv.contains("last_check_boot") }
        return shouldSkipRecentNotificationCheck(
            mid = mid,
            lastMid = savedMid,
            nowElapsedMs = monotonicElapsedMs(),
            lastAtElapsedMs = savedAt,
            bootCount = 0L,
            lastBootCount = savedBoot,
        )
    }

    actual suspend fun markChecked(context: PlatformContext, mid: Long) {
        store(context).edit {
            putLong("last_check_mid", mid)
            putLong("last_check_elapsed_ms", monotonicElapsedMs())
            putLong("last_check_boot", 0L)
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
        decode(store(context).getString("states_json", null))[mid.toString()]
            ?: AccountNotificationState()

    actual suspend fun putState(context: PlatformContext, mid: Long, state: AccountNotificationState) {
        val kv = store(context)
        val updated = decode(kv.getString("states_json", null)) + (mid.toString() to state)
        kv.edit { putString("states_json", json.encodeToString(updated)) }
    }

    actual suspend fun clearAll(context: PlatformContext) {
        store(context).edit { clear() }
    }
}
