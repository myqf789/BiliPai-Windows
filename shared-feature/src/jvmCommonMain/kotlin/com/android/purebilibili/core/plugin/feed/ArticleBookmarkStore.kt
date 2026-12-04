package com.android.purebilibili.core.plugin.feed

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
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
data class SavedArticleBookmark(
    val key: String,
    val item: ParsedFeedItem,
    val isFavorite: Boolean = false,
    val isReadLater: Boolean = false,
    val fullBodyHtml: String? = null,
    val savedAtEpochMs: Long = 0L,
)

internal fun toggleArticleBookmarkList(
    current: List<SavedArticleBookmark>,
    item: ParsedFeedItem,
    toggleFavorite: Boolean = false,
    toggleReadLater: Boolean = false,
    fullBodyHtml: String? = null,
    nowMs: Long = System.currentTimeMillis(),
): List<SavedArticleBookmark> {
    val key = feedItemKey(item)
    val existing = current.firstOrNull { it.key == key }
    val nextFavorite = if (toggleFavorite) !(existing?.isFavorite ?: false) else (existing?.isFavorite ?: false)
    val nextReadLater = if (toggleReadLater) !(existing?.isReadLater ?: false) else (existing?.isReadLater ?: false)
    val others = current.filterNot { it.key == key }
    if (!nextFavorite && !nextReadLater) return others
    val compactItem = if (item.htmlContent.length > 80_000) item.copy(htmlContent = item.summary) else item
    val safeBody = (fullBodyHtml ?: existing?.fullBodyHtml)?.takeIf { it.length <= 120_000 }
    val updated = SavedArticleBookmark(
        key = key,
        item = compactItem,
        isFavorite = nextFavorite,
        isReadLater = nextReadLater,
        fullBodyHtml = safeBody,
        savedAtEpochMs = nowMs,
    )
    return (listOf(updated) + others).take(300)
}

/** 文章收藏与稍后读本地仓库：文章滑出 RSS 缓存队列后仍可离线阅读。 */
object ArticleBookmarkStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()
    private val mutex = Mutex()

    suspend fun listAsync(context: PlatformContext): List<SavedArticleBookmark> = mutex.withLock {
        withContext(Dispatchers.IO) { read(context) }
    }

    suspend fun toggleFavorite(
        context: PlatformContext,
        item: ParsedFeedItem,
        fullBodyHtml: String? = null,
    ): SavedArticleBookmark? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context)
            val next = toggleArticleBookmarkList(
                current = current,
                item = item,
                toggleFavorite = true,
                fullBodyHtml = fullBodyHtml,
            )
            write(context, next)
            next.firstOrNull { it.key == feedItemKey(item) }
        }
    }

    suspend fun toggleReadLater(
        context: PlatformContext,
        item: ParsedFeedItem,
        fullBodyHtml: String? = null,
    ): SavedArticleBookmark? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = read(context)
            val next = toggleArticleBookmarkList(
                current = current,
                item = item,
                toggleReadLater = true,
                fullBodyHtml = fullBodyHtml,
            )
            write(context, next)
            next.firstOrNull { it.key == feedItemKey(item) }
        }
    }

    suspend fun updateFullBodyIfSaved(context: PlatformContext, key: String, html: String) {
        if (html.length > 120_000) return
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val current = read(context)
                if (current.none { it.key == key }) return@withContext
                val updated = current.map { entry ->
                    if (entry.key == key && entry.fullBodyHtml != html) entry.copy(fullBodyHtml = html)
                    else entry
                }
                if (updated != current) write(context, updated)
            }
        }
    }

    private fun read(context: PlatformContext): List<SavedArticleBookmark> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SavedArticleBookmark>>(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    private fun write(context: PlatformContext, bookmarks: List<SavedArticleBookmark>) {
        writeFileAtomically(file(context), json.encodeToString(bookmarks))
        _revision.update { it + 1 }
    }

    private fun file(context: PlatformContext): File =
        File(AppPaths.filesDir(context.appScopeContext(), "plugin"), "article_bookmarks.json")
}
