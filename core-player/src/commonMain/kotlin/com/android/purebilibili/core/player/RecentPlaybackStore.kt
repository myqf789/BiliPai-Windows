package com.android.purebilibili.core.player

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.ViewInfo
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Bounded, account-scoped metadata. CID and completion use the shared progress policy. */
class RecentPlaybackStore(context: PlatformContext) {
    private val store = KeyValueStoreFactory.open(context.appScopeContext(), "tv_recent_playback")
    private val lock = PlatformLock()
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(mid: Long?) = "recent:${mid ?: 0}"

    fun items(mid: Long?): List<VideoItem> = lock.withLock {
        readItemsLocked(mid)
    }

    fun save(mid: Long?, info: ViewInfo, positionMs: Long, durationMs: Long) = lock.withLock {
        if (info.bvid.isBlank() || info.cid <= 0 || positionMs < 5_000) return@withLock
        val previous = readItemsLocked(mid).filterNot { it.bvid == info.bvid }
        val resume = resolvePlaybackResumePosition(null, positionMs, null, durationMs)
        val next = if (resume > 0) {
            listOf(
                VideoItem(
                    aid = info.aid,
                    bvid = info.bvid,
                    cid = info.cid,
                    title = info.title,
                    pic = info.pic,
                    owner = info.owner,
                    progress = (positionMs / 1000).toInt(),
                    duration = (durationMs / 1000).toInt(),
                    view_at = currentEpochTimeMs() / 1000,
                )
            ) + previous
        } else {
            previous
        }
        writeLocked(mid, next)
    }

    fun mergeHistory(mid: Long?, history: List<VideoItem>) = lock.withLock {
        if (mid == null) return@withLock
        val local = readItemsLocked(mid)
        val completed = history.filter {
            it.cid > 0 && (it.progress == -1 || it.duration > 0 && it.progress > it.duration * .95)
        }
        val candidates = (
            local + history.filter {
                it.cid > 0 && resolvePlaybackResumePosition(
                    null,
                    it.progress * 1000L,
                    null,
                    it.duration * 1000L,
                ) > 0
            }
            )
            .filterNot { item -> completed.any { it.bvid == item.bvid && it.cid == item.cid && it.view_at >= item.view_at } }
            .sortedByDescending { it.view_at }
            .distinctBy { it.bvid }
        writeLocked(mid, candidates)
    }

    fun remove(mid: Long?, bvid: String) = lock.withLock {
        writeLocked(mid, readItemsLocked(mid).filterNot { it.bvid == bvid })
    }

    fun clear(mid: Long?) = lock.withLock {
        writeLocked(mid, emptyList())
    }

    private fun readItemsLocked(mid: Long?): List<VideoItem> = runCatching {
        json.decodeFromString<List<VideoItem>>(store.getString(key(mid), "[]") ?: "[]")
    }.getOrDefault(emptyList())

    private fun writeLocked(mid: Long?, items: List<VideoItem>) {
        store.edit {
            putString(key(mid), json.encodeToString(items.take(100)))
        }
    }
}
