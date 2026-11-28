package com.android.purebilibili.core.player

import com.android.purebilibili.core.network.CoreDataLog as Logger
import com.android.purebilibili.core.platform.KeyValueStore
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Playback Progress Manager
 *
 * Handles playback progress save/restore with persistent storage:
 * - Cache playback position for each video
 * - Save current position when switching videos
 * - Restore position when returning to a video
 * - Persist progress to platform [KeyValueStore]
 *
 * Requirement Reference: AC1.4 - Progress managed by PlaybackProgressManager
 */
class PlaybackProgressManager internal constructor(
    private val accountMidProvider: (() -> Long)? = null,
) {
    constructor() : this(accountMidProvider = null)

    companion object {
        private const val TAG = "PlaybackProgressManager"
        private const val PREFS_NAME = "video_progress"
        private const val KEY_PROGRESS_ENTRIES = "__progress_entries_v1__"
        private const val GUEST_SCOPE_PREFIX = "guest:"
        private const val MIN_PROGRESS_TO_SAVE = 5000L // 5秒以上才保存
        // 有界化上限：每看一个视频最多写 2 个 key（cid 级 + bvid 级），4096 条覆盖极长的
        // 观看历史；超过后按最旧淘汰，内存与磁盘都保持有界。
        private const val MAX_CACHED_PROGRESS_ENTRIES = 4096

        private val instanceLock = PlatformLock()
        private var instance: PlaybackProgressManager? = null

        fun getInstance(context: PlatformContext): PlaybackProgressManager {
            return instance ?: instanceLock.withLock {
                instance ?: PlaybackProgressManager().also {
                    it.init(context)
                    instance = it
                }
            }
        }
    }

    // savedAtMs 仅用于内存淘汰排序，不落盘；加载时按加载顺序编号。
    private data class ProgressEntry(val positionMs: Long, val savedAtMs: Long)

    private val lock = PlatformLock()
    private val json = Json { ignoreUnknownKeys = true }
    private var appContext: PlatformContext? = null
    private var store: KeyValueStore? = null
    private val memoryCache = HashMap<String, ProgressEntry>()

    private fun effectiveAccountMid(): Long {
        accountMidProvider?.let { return it().coerceAtLeast(0L) }
        return resolveDefaultWatchHistoryAccountMid(appContext).coerceAtLeast(0L)
    }

    private fun buildLegacyProgressKey(bvid: String, cid: Long): String {
        return if (cid > 0L) "$bvid#$cid" else bvid
    }

    private fun buildScopedProgressKey(accountMid: Long, bvid: String, cid: Long): String {
        val prefix = if (accountMid > 0L) "$accountMid:" else GUEST_SCOPE_PREFIX
        return "$prefix${buildLegacyProgressKey(bvid, cid)}"
    }

    /**
     * Initialize with [PlatformContext] (Android Context / Desktop portable storage context).
     */
    fun init(context: PlatformContext) {
        val application = context.appScopeContext()
        val count = lock.withLock {
            appContext = application
            if (store == null) {
                store = KeyValueStoreFactory.open(application, PREFS_NAME)
                resolveDefaultWatchHistoryAccountMid(application)
                loadFromStoreLocked(application)
            }
            memoryCache.size
        }
        Logger.d(TAG, "Initialized with $count cached positions")
    }

    /**
     * Save playback position
     */
    fun savePosition(bvid: String, cid: Long, positionMs: Long, durationMs: Long = 0L) {
        if (bvid.isEmpty() || positionMs < MIN_PROGRESS_TO_SAVE) return
        val accountMid = effectiveAccountMid()
        val key = buildScopedProgressKey(accountMid, bvid, cid)

        // 至少 95% 且距片尾不超过 60 秒，才视为已看完并清除记录
        val completionPositionMs = resolvePlaybackCompletionPositionMs(durationMs)
        if (durationMs > 0 && positionMs >= completionPositionMs) {
            clearPosition(bvid, cid)
            Logger.d(TAG, "Video $key completed (${positionMs}ms / ${durationMs}ms), cleared progress")
            return
        }

        val savedAtMs = currentEpochTimeMs()
        val bvidFallbackKey = if (cid > 0L) buildScopedProgressKey(accountMid, bvid, cid = 0L) else null
        lock.withLock {
            memoryCache[key] = ProgressEntry(positionMs, savedAtMs)
            if (bvidFallbackKey != null) {
                // 空间页等入口拿不到 cid 时，用 bvid 级进度兜底；播放器加载后仍优先 cid 精确进度。
                memoryCache[bvidFallbackKey] = ProgressEntry(positionMs, savedAtMs)
            }
            evictOldestIfNeededLocked()
            persistEntriesLocked()
        }
        Logger.d(TAG, "Saved position for $key: ${positionMs}ms")
    }

    fun savePosition(bvid: String, positionMs: Long, durationMs: Long = 0L) {
        savePosition(bvid, cid = 0L, positionMs = positionMs, durationMs = durationMs)
    }

    /**
     * Save position (without duration check)
     */
    fun savePosition(bvid: String, positionMs: Long) {
        savePosition(bvid, cid = 0L, positionMs = positionMs, durationMs = 0L)
    }

    /**
     * Get cached playback position
     * [性能关键路径] 滑动列表热路径，严禁同步读磁盘、严禁高频输出日志。
     */
    fun getCachedPosition(bvid: String, cid: Long): Long {
        if (bvid.isEmpty()) return 0L
        val accountMid = effectiveAccountMid()
        val key = buildScopedProgressKey(accountMid, bvid, cid)
        val legacyKey = if (accountMid == 0L) buildLegacyProgressKey(bvid, cid) else null
        return lock.withLock {
            memoryCache[key]?.positionMs?.takeIf { it > 0L }
                ?: legacyKey?.let { memoryCache[it]?.positionMs?.takeIf { pos -> pos > 0L } }
                ?: 0L
        }
    }

    fun getCachedPosition(bvid: String): Long {
        return getCachedPosition(bvid, cid = 0L)
    }

    /**
     * Clear position cache for a specific video
     */
    fun clearPosition(bvid: String, cid: Long) {
        val accountMid = effectiveAccountMid()
        val key = buildScopedProgressKey(accountMid, bvid, cid)
        val bvidKey = if (cid > 0L) buildScopedProgressKey(accountMid, bvid, cid = 0L) else null
        val legacyKey = if (accountMid == 0L) buildLegacyProgressKey(bvid, cid) else null
        val legacyBvidKey = if (accountMid == 0L && cid > 0L) buildLegacyProgressKey(bvid, cid = 0L) else null
        lock.withLock {
            memoryCache.remove(key)
            bvidKey?.let(memoryCache::remove)
            legacyKey?.let(memoryCache::remove)
            legacyBvidKey?.let(memoryCache::remove)
            persistEntriesLocked()
        }
        Logger.d(TAG, "Cleared position for $key")
    }

    fun clearPosition(bvid: String) {
        clearPosition(bvid, cid = 0L)
    }

    /**
     * Clear all position caches
     */
    fun clearAll() {
        val context = lock.withLock {
            memoryCache.clear()
            store?.edit {
                remove(KEY_PROGRESS_ENTRIES)
            }
            appContext
        }
        if (context != null) {
            clearLegacyProgressEntries(context, PREFS_NAME)
        }
        Logger.d(TAG, "Cleared all positions")
    }

    /**
     * Check if there is cached position for a video
     */
    fun hasPosition(bvid: String, cid: Long): Boolean {
        return getCachedPosition(bvid, cid) > 0
    }

    fun hasPosition(bvid: String): Boolean {
        return hasPosition(bvid, cid = 0L)
    }

    /**
     * Get the number of cached positions
     */
    fun getCacheSize(): Int = lock.withLock { memoryCache.size }

    private fun loadFromStoreLocked(context: PlatformContext) {
        var loadOrder = 0L
        loadLegacyProgressEntries(context, PREFS_NAME).forEach { (key, value) ->
            if (key != KEY_PROGRESS_ENTRIES && value > 0L) {
                memoryCache[key] = ProgressEntry(value, loadOrder++)
            }
        }
        val raw = store?.getString(KEY_PROGRESS_ENTRIES, null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                json.decodeFromString<Map<String, Long>>(raw)
            }.getOrNull()?.forEach { (key, value) ->
                if (value > 0L) {
                    memoryCache[key] = ProgressEntry(value, loadOrder++)
                }
            }
        }
        evictOldestIfNeededLocked()
    }

    private fun persistEntriesLocked() {
        val activeStore = store ?: return
        val snapshot = HashMap<String, Long>(memoryCache.size)
        memoryCache.forEach { (key, entry) ->
            if (entry.positionMs > 0L) {
                snapshot[key] = entry.positionMs
            }
        }
        val encoded = json.encodeToString(snapshot)
        activeStore.edit {
            putString(KEY_PROGRESS_ENTRIES, encoded)
        }
    }

    internal fun seedLegacyEntryForTest(rawKey: String, positionMs: Long) {
        if (positionMs > 0L) {
            lock.withLock {
                memoryCache[rawKey] = ProgressEntry(positionMs, 0L)
            }
        }
    }

    /** 超过 [MAX_CACHED_PROGRESS_ENTRIES] 时按最旧淘汰，内存与磁盘同步删除保持有界。 */
    private fun evictOldestIfNeededLocked() {
        val overflow = memoryCache.size - MAX_CACHED_PROGRESS_ENTRIES
        if (overflow <= 0) return
        val evicted = memoryCache.entries.asSequence()
            .sortedBy { it.value.savedAtMs }
            .take(overflow)
            .map { it.key }
            .toList()
        evicted.forEach(memoryCache::remove)
        Logger.d(TAG, "Evicted ${evicted.size} oldest progress entries")
    }
}
