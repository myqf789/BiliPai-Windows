package com.android.purebilibili.core.plugin.feed

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class SavedSubscriptionFeed(
    val id: String,
    val title: String,
    val url: String,
    val enabled: Boolean = true,
    /** 分组名，空串表示未分组；OPML 导入时取父级文件夹名。 */
    val group: String = "",
)

object SubscriptionFeedStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()
    private val mutex = Mutex()

    suspend fun list(context: PlatformContext): List<SavedSubscriptionFeed> = mutex.withLock {
        withContext(Dispatchers.IO) { read(context) }
    }

    /** 同步读取：仅供无法改为挂起调用的同步路径（如 FeedSourceCatalog）使用；写路径一律走 suspend。 */
    fun listBlocking(context: PlatformContext): List<SavedSubscriptionFeed> = read(context)

    suspend fun addAll(context: PlatformContext, imported: List<ImportedSubscription>): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context).toMutableList()
            val seen = current.map { it.url }.toMutableSet()
            val usedIds = current.map { it.id }.toMutableSet()
            var added = 0
            imported.forEach { item ->
                val url = item.url.trim()
                if (!isHttpFeedUrl(url) || !seen.add(url)) return@forEach
                val feed = SavedSubscriptionFeed(
                    id = uniqueFeedId(url, usedIds),
                    title = item.title.trim().ifBlank { url },
                    url = url,
                    group = item.group.trim(),
                )
                usedIds += feed.id
                current += feed
                added += 1
            }
            if (added > 0) write(context, current)
            added
        }
    }

    suspend fun add(
        context: PlatformContext,
        title: String,
        url: String,
        group: String = "",
    ): Result<SavedSubscriptionFeed> {
        val trimmedUrl = url.trim()
        if (!isHttpFeedUrl(trimmedUrl)) {
            return Result.failure(IllegalArgumentException("只接受 http 或 https 订阅地址"))
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val feed = SavedSubscriptionFeed(
                    id = uniqueFeedId(trimmedUrl, current.map { it.id }.toSet()),
                    title = title.trim().ifBlank { trimmedUrl },
                    url = trimmedUrl,
                    group = group.trim(),
                )
                write(context, current.filterNot { it.url == feed.url } + feed)
                Result.success(feed)
            }
        }
    }

    /** 编辑现有订阅的名称、地址或分组；地址变更时校验合法性与去重。 */
    suspend fun updateFeed(
        context: PlatformContext,
        id: String,
        title: String,
        url: String,
        group: String,
    ): Result<SavedSubscriptionFeed> {
        val trimmedUrl = url.trim()
        if (!isHttpFeedUrl(trimmedUrl)) {
            return Result.failure(IllegalArgumentException("只接受 http 或 https 订阅地址"))
        }
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val existing = current.firstOrNull { it.id == id }
                    ?: return@withContext Result.failure(IllegalArgumentException("订阅不存在"))
                if (current.any { it.id != id && it.url == trimmedUrl }) {
                    return@withContext Result.failure(IllegalArgumentException("该订阅地址已存在"))
                }
                val updated = existing.copy(
                    title = title.trim().ifBlank { trimmedUrl },
                    url = trimmedUrl,
                    group = group.trim(),
                )
                if (updated != existing) {
                    write(context, current.map { if (it.id == id) updated else it })
                }
                Result.success(updated)
            }
        }
    }

    suspend fun remove(context: PlatformContext, id: String) {
        removeAll(context, setOf(id))
    }

    suspend fun removeAll(context: PlatformContext, ids: Set<String>): Int {
        if (ids.isEmpty()) return 0
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val remaining = current.filterNot { it.id in ids }
                val removed = current.size - remaining.size
                if (removed > 0) write(context, remaining)
                removed
            }
        }
    }

    suspend fun setEnabled(context: PlatformContext, id: String, enabled: Boolean) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                write(context, read(context).map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    /** 按分组批量启用或停用订阅；返回实际发生状态变化的条目数。 */
    suspend fun setGroupEnabled(context: PlatformContext, group: String, enabled: Boolean): Int {
        val normalized = group.trim()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyGroupEnabled(current, normalized, enabled)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 批量启用或停用所选订阅。 */
    suspend fun setEnabledForIds(context: PlatformContext, ids: Set<String>, enabled: Boolean): Int {
        if (ids.isEmpty()) return 0
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyBatchEnabled(current, ids, enabled)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 批量修改所选订阅的分组。 */
    suspend fun setGroupForIds(context: PlatformContext, ids: Set<String>, group: String): Int {
        if (ids.isEmpty()) return 0
        val normalized = group.trim()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                val updated = applyBatchGroup(current, ids, normalized)
                val changed = current.zip(updated).count { it.first != it.second }
                if (changed > 0) write(context, updated)
                changed
            }
        }
    }

    /** 后台标题补全用：仅在标题确实变化时写入，避免 revision 空转。 */
    suspend fun updateTitle(context: PlatformContext, id: String, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                if (current.none { it.id == id && it.title != trimmed }) return@withContext
                write(context, current.map { if (it.id == id) it.copy(title = trimmed) else it })
            }
        }
    }

    /** 设置分组；空串表示移出分组。仅变化时写入。 */
    suspend fun setGroup(context: PlatformContext, id: String, group: String) {
        val normalized = group.trim()
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                if (current.none { it.id == id && it.group != normalized }) return@withContext
                write(context, current.map { if (it.id == id) it.copy(group = normalized) else it })
            }
        }
    }

    private fun uniqueFeedId(url: String, usedIds: Set<String>): String {
        val base = url.hashCode().toUInt().toString(16)
        if (base !in usedIds) return base
        var suffix = 1
        while (true) {
            val candidate = "$base-$suffix"
            if (candidate !in usedIds) return candidate
            suffix += 1
        }
    }

    private fun write(context: PlatformContext, feeds: List<SavedSubscriptionFeed>) {
        writeFileAtomically(file(context), json.encodeToString(feeds))
        _revision.update { it + 1 }
    }

    private fun read(context: PlatformContext): List<SavedSubscriptionFeed> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SavedSubscriptionFeed>>(file.readText(Charsets.UTF_8))
        }.getOrElse { error ->
            Logger.w(
                "SubscriptionFeedStore",
                "订阅列表文件解析失败，暂按空列表处理: ${error.message}"
            )
            emptyList()
        }
    }

    private fun file(context: PlatformContext): File =
        File(AppPaths.filesDir(context.appScopeContext(), "plugin"), "subscription_feeds.json")
}

internal fun applyGroupEnabled(
    feeds: List<SavedSubscriptionFeed>,
    group: String,
    enabled: Boolean,
): List<SavedSubscriptionFeed> {
    val normalized = group.trim()
    return feeds.map { feed ->
        if (feed.group.trim() == normalized && feed.enabled != enabled) feed.copy(enabled = enabled)
        else feed
    }
}

internal fun applyBatchEnabled(
    feeds: List<SavedSubscriptionFeed>,
    ids: Set<String>,
    enabled: Boolean,
): List<SavedSubscriptionFeed> {
    return feeds.map { feed ->
        if (feed.id in ids && feed.enabled != enabled) feed.copy(enabled = enabled)
        else feed
    }
}

internal fun applyBatchGroup(
    feeds: List<SavedSubscriptionFeed>,
    ids: Set<String>,
    group: String,
): List<SavedSubscriptionFeed> {
    val normalized = group.trim()
    return feeds.map { feed ->
        if (feed.id in ids && feed.group != normalized) feed.copy(group = normalized)
        else feed
    }
}
