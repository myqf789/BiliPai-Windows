package com.android.purebilibili.feature.personal

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile

/**
 * 本地完结纪念短评存储，严格按账号 mid 隔离，不上传云端。
 */
object CompletionKeepsakeStore {
    private const val PREFS_NAME = "completion_keepsakes"
    private const val MAX_RECORDS_PER_ACCOUNT = 120
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** `:app` 宿主可注册桌面小组件刷新钩子，避免 `:shared-feature` 反向依赖 `:app`。 */
    @Volatile
    var onRecordsChanged: ((PlatformContext) -> Unit)? = null

    private fun accountKey(accountMid: Long? = TokenManager.midCache): String =
        "records_${accountMid ?: 0L}"

    private fun dismissedKey(accountMid: Long? = TokenManager.midCache): String =
        "dismissed_${accountMid ?: 0L}"

    suspend fun loadRecords(
        context: PlatformContext,
        accountMid: Long? = TokenManager.midCache,
    ): List<CompletionKeepsakeRecord> = withContext(Dispatchers.IO) {
        val raw = KeyValueStoreFactory.open(context, PREFS_NAME)
            .getString(accountKey(accountMid), null)
            ?: return@withContext emptyList()
        runCatching {
            json.decodeFromString(ListSerializer(CompletionKeepsakeRecord.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun shouldPrompt(
        context: PlatformContext,
        keepsakeId: String,
        accountMid: Long? = TokenManager.midCache,
    ): Boolean = withContext(Dispatchers.IO) {
        val kv = KeyValueStoreFactory.open(context, PREFS_NAME)
        val dismissed = kv.getStringSet(dismissedKey(accountMid), emptySet()).orEmpty()
        if (keepsakeId in dismissed) return@withContext false
        val records = loadRecords(context, accountMid)
        records.none { it.id == keepsakeId }
    }

    suspend fun markDismissed(
        context: PlatformContext,
        keepsakeId: String,
        accountMid: Long? = TokenManager.midCache,
    ) = withContext(Dispatchers.IO) {
        val kv = KeyValueStoreFactory.open(context, PREFS_NAME)
        val updated = kv.getStringSet(dismissedKey(accountMid), emptySet()).orEmpty().toMutableSet()
        updated += keepsakeId
        kv.edit { putStringSet(dismissedKey(accountMid), updated) }
    }

    suspend fun saveRecord(
        context: PlatformContext,
        record: CompletionKeepsakeRecord,
        accountMid: Long? = TokenManager.midCache,
    ) = withContext(Dispatchers.IO) {
        val existing = loadRecords(context, accountMid)
            .filterNot { it.id == record.id }
        val updated = (listOf(record) + existing).take(MAX_RECORDS_PER_ACCOUNT)
        val encoded = json.encodeToString(ListSerializer(CompletionKeepsakeRecord.serializer()), updated)
        val kv = KeyValueStoreFactory.open(context, PREFS_NAME)
        val dismissed = kv.getStringSet(dismissedKey(accountMid), emptySet()).orEmpty().toMutableSet()
        dismissed += record.id
        kv.edit {
            putString(accountKey(accountMid), encoded)
            putStringSet(dismissedKey(accountMid), dismissed)
        }
        onRecordsChanged?.invoke(context)
    }

    suspend fun deleteRecord(
        context: PlatformContext,
        keepsakeId: String,
        accountMid: Long? = TokenManager.midCache,
    ) = withContext(Dispatchers.IO) {
        val updated = loadRecords(context, accountMid).filterNot { it.id == keepsakeId }
        val encoded = json.encodeToString(ListSerializer(CompletionKeepsakeRecord.serializer()), updated)
        KeyValueStoreFactory.open(context, PREFS_NAME).edit {
            putString(accountKey(accountMid), encoded)
        }
        onRecordsChanged?.invoke(context)
    }
}
