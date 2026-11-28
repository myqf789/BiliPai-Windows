package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.platform.AppPreferencesStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 听视频/音乐播放记录：最近播放列表（含播放次数）+ 冷启动续播会话。 */
@Serializable
data class PlayHistoryEntry(
    val bvid: String,
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val durationSec: Long = 0L,
    val playCount: Int = 1,
    val lastPlayedAtMs: Long = 0L,
)

@Serializable
data class PlayLastSession(
    val bvid: String,
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val positionMs: Long = 0L,
    val savedAtMs: Long = 0L,
)

object PlayHistoryStore {
    private val KEY_LAST_SESSION = stringPreferencesKey("audio_last_session_v1")
    private const val MAX_ENTRIES = 300
    private val json = Json { ignoreUnknownKeys = true }

    fun recent(context: PlatformContext, limit: Int = 100): Flow<List<PlayHistoryEntry>> = flow {
        val dao = AudioLibraryDatabase.ready(context).library()
        emitAll(dao.recent(limit.coerceIn(0, MAX_ENTRIES)).map { rows -> rows.map { it.entry } })
    }

    fun lastSession(context: PlatformContext): Flow<PlayLastSession?> =
        AppPreferencesStoreFactory.get(context, "settings_prefs").data.map { prefs ->
            decodeSession(prefs[KEY_LAST_SESSION])
        }

    suspend fun record(context: PlatformContext, entry: PlayHistoryEntry) {
        AudioLibraryDatabase.ready(context).library().record(entry)
    }

    suspend fun saveLastSession(context: PlatformContext, session: PlayLastSession) {
        AppPreferencesStoreFactory.get(context, "settings_prefs").edit { prefs ->
            prefs[KEY_LAST_SESSION] = json.encodeToString(session)
        }
    }

    private fun decodeSession(raw: String?): PlayLastSession? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<PlayLastSession>(raw) }.getOrNull()
    }
}
