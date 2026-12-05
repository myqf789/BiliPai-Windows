package com.android.purebilibili.feature.article

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 阅读偏好全局共用，正文位置按文章保存，最多保留最近 100 篇。 */
internal object ArticleReadingStore {
    private const val STORE_NAME = "article_reading"
    private val revision = MutableStateFlow(0L)

    private fun store(context: PlatformContext) =
        KeyValueStoreFactory.open(context, STORE_NAME)

    fun readPreferences(context: PlatformContext): ArticleReadingPreferences {
        val kv = store(context)
        return normalizeArticleReadingPreferences(
            kv.getInt("font_size", 16),
            kv.getInt("line_spacing", 100),
        )
    }

    fun observePreferences(context: PlatformContext): Flow<ArticleReadingPreferences> =
        revision.map { readPreferences(context) }.distinctUntilChanged()

    fun savePreferences(context: PlatformContext, value: ArticleReadingPreferences) {
        val normalized = normalizeArticleReadingPreferences(value.fontSizeSp, value.lineSpacingPercent)
        store(context).edit {
            putInt("font_size", normalized.fontSizeSp)
            putInt("line_spacing", normalized.lineSpacingPercent)
        }
        revision.value++
    }

    fun readCollectionArticle(context: PlatformContext, collectionId: Long): Long? =
        store(context).getLong("collection:$collectionId", 0L).takeIf { it > 0L }

    fun observeCollectionArticle(context: PlatformContext, collectionId: Long): Flow<Long?> =
        revision.map { readCollectionArticle(context, collectionId) }.distinctUntilChanged()

    @Synchronized
    fun saveCollectionArticle(context: PlatformContext, collectionId: Long, articleId: Long) {
        if (collectionId <= 0L || articleId <= 0L) return
        val kv = store(context)
        val recent = kv.getString("recent_collections", "").orEmpty().split(',')
            .mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0L && id != collectionId } }
        kv.edit {
            recent.drop(99).forEach { remove("collection:$it") }
            putString("recent_collections", (listOf(collectionId) + recent.take(99)).joinToString(","))
            putLong("collection:$collectionId", articleId)
        }
        revision.value++
    }

    fun readPosition(context: PlatformContext, articleId: Long): ArticleReadingPosition {
        val parts = store(context).getString("position:$articleId", null)?.split(':').orEmpty()
        return ArticleReadingPosition(
            parts.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(-1) ?: -1,
            parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        )
    }

    @Synchronized
    fun savePosition(context: PlatformContext, articleId: Long, value: ArticleReadingPosition) {
        if (articleId <= 0L) return
        val kv = store(context)
        val ids = kv.getString("recent_articles", "").orEmpty().split(',')
            .mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0L && id != articleId } }
        kv.edit {
            ids.drop(99).forEach { remove("position:$it") }
            putString("recent_articles", (listOf(articleId) + ids.take(99)).joinToString(","))
            putString("position:$articleId", "${value.blockIndex}:${value.offset}")
        }
        revision.value++
    }
}
