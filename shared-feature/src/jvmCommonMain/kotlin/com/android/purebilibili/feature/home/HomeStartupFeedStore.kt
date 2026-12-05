package com.android.purebilibili.feature.home

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.plugin.feed.writeFileAtomically
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.HomeStartupFeedKey
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class HomeStartupFeedSnapshot(
    val key: HomeStartupFeedKey,
    val savedAtMs: Long,
    val videos: List<VideoItem>,
)

/** 仅保留最近一次推荐首屏，用于冷启动网络请求失败时的离线兜底。分页、网络请求身份和临时反馈仍由正式请求维护。 */
object HomeStartupFeedStore {
    private const val TAG = "HomeStartupFeed"
    private const val MAX_CARDS = 12
    private const val MAX_AGE_MS = 24 * 60 * 60 * 1_000L
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    private fun file(context: PlatformContext) =
        File(AppPaths.cacheDir(context.appScopeContext(), "home"), "home_startup_feed_v1.json")

    suspend fun read(context: PlatformContext, key: HomeStartupFeedKey): List<VideoItem> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val target = file(context)
                if (!target.exists()) return@withLock emptyList()
                val snapshot = try {
                    json.decodeFromString(HomeStartupFeedSnapshot.serializer(), target.readText(Charsets.UTF_8))
                } catch (_: FileNotFoundException) {
                    return@withLock emptyList()
                } catch (error: SerializationException) {
                    PlatformLog.w(TAG, "Invalid startup feed snapshot", error)
                    return@withLock emptyList()
                } catch (error: IOException) {
                    PlatformLog.w(TAG, "Could not read startup feed snapshot", error)
                    return@withLock emptyList()
                }
                val ageMs = currentEpochMillis() - snapshot.savedAtMs
                if (snapshot.key == key && ageMs in 0L..MAX_AGE_MS) snapshot.videos else emptyList()
            }
        }

    suspend fun save(
        context: PlatformContext,
        key: HomeStartupFeedKey,
        videos: List<VideoItem>,
        isCurrent: suspend () -> Boolean,
    ) = withContext(Dispatchers.IO) {
        val cards = videos.take(MAX_CARDS).map { it.copy(trackId = "", recommendationFeedback = null) }
        val snapshot = HomeStartupFeedSnapshot(key, currentEpochMillis(), cards)
        val content = json.encodeToString(HomeStartupFeedSnapshot.serializer(), snapshot)
        mutex.withLock {
            if (!isCurrent()) return@withLock
            val target = file(context)
            try {
                writeFileAtomically(target, content)
            } catch (error: IOException) {
                PlatformLog.w(TAG, "Could not save startup feed snapshot", error)
            }
        }
    }
}
