package com.android.purebilibili.core.util

import com.android.purebilibili.core.bridge.PlaybackMediaCacheHooks
import com.android.purebilibili.core.cache.PlayUrlCache
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.FavoriteFolderCoverCache
import com.android.purebilibili.core.store.FollowingCacheStore
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.data.repository.VideoRepository
import java.io.File

internal object CacheFileOps {
    private const val TAG = "CacheUtils"

    fun computeSharedBreakdown(
        context: PlatformContext,
        imageMemoryCache: Long,
        cacheRoots: List<File?>,
        extraDirs: List<File?> = emptyList(),
    ): CacheUtils.CacheBreakdown {
        var imageDiskCache = 0L
        var httpCache = 0L
        var otherCache = 0L

        val playUrlMemoryCache = PlayUrlCache.size() * 2048L
        val subtitleDanmakuMemoryCache =
            VideoRepository.getSubtitleCueCacheStats().estimatedBytes +
                DanmakuRepository.getDanmakuCacheStats().totalBytes

        cacheRoots.filterNotNull().distinctBy { it.absolutePath }.forEach { dir ->
            if (!dir.exists()) return@forEach
            dir.walkTopDown()
                .filter { it.isFile }
                .forEach { file ->
                    val size = file.length()
                    val path = file.absolutePath
                    when {
                        path.contains("image_cache") || path.contains("public_content_images") ->
                            imageDiskCache += size
                        path.contains("playback_media_cache") -> Unit
                        path.contains("http_cache") || path.contains("okhttp") ->
                            httpCache += size
                        else -> otherCache += size
                    }
                }
        }
        val playbackMediaCache = PlaybackMediaCacheHooks.estimateBytes(context)
        otherCache += Logger.getPrivateLogArtifactsSize(context)
        extraDirs.filterNotNull().forEach { otherCache += getDirSizeFast(it) }

        return CacheUtils.CacheBreakdown(
            imageDiskCache = imageDiskCache,
            imageMemoryCache = imageMemoryCache,
            httpCache = httpCache,
            playbackMediaCache = playbackMediaCache,
            otherCache = otherCache,
            playUrlMemoryCache = playUrlMemoryCache,
            subtitleDanmakuMemoryCache = subtitleDanmakuMemoryCache,
        )
    }

    suspend fun clearSharedTarget(
        context: PlatformContext,
        target: CacheClearTarget,
        selectedTargets: Set<CacheClearTarget>,
        clearImageCaches: suspend () -> Unit,
        clearTempDirs: (excludePatterns: List<String>) -> Unit,
    ) {
        when (target) {
            CacheClearTarget.IMAGE_PREVIEW -> {
                clearImageCaches()
                Logger.d(TAG, " Image preview cache cleared")
            }
            CacheClearTarget.PLAYBACK_QUALITY -> {
                clearPlaybackQualityCaches()
                Logger.d(TAG, " Playback quality cache cleared")
            }
            CacheClearTarget.SUBTITLE_DANMAKU -> {
                clearSubtitleDanmakuCaches()
                Logger.d(TAG, " Subtitle and danmaku cache cleared")
            }
            CacheClearTarget.NETWORK -> {
                evictNetworkCache(context, throwOnMediaError = true)
                Logger.d(TAG, " Network cache cleared")
            }
            CacheClearTarget.TEMP_FILES_AND_LOGS -> {
                val excludePatterns = buildList {
                    if (CacheClearTarget.IMAGE_PREVIEW !in selectedTargets) add("image_cache")
                    if (CacheClearTarget.NETWORK !in selectedTargets) {
                        add("okhttp")
                        add("http_cache")
                        add("playback_media_cache")
                    }
                }
                clearTempDirs(excludePatterns)
                Logger.clearPrivateLogArtifacts(context)
                Logger.d(TAG, " Temp files and log artifacts cleared")
            }
            CacheClearTarget.APP_METADATA -> {
                clearAppMetadata(context)
                Logger.d(TAG, " App metadata cache cleared")
            }
        }
    }

    fun clearPlayUrlAndMemoryCaches() {
        PlayUrlCache.clear()
        VideoRepository.clearVideoDetailCaches()
        VideoRepository.clearSubtitleCueCache()
        DanmakuRepository.clearDanmakuCache()
    }

    fun clearPlaybackQualityCaches() {
        PlayUrlCache.clear()
        VideoRepository.clearVideoDetailCaches()
        PlaybackCooldownManager.clearAll()
    }

    fun clearSubtitleDanmakuCaches() {
        VideoRepository.clearSubtitleCueCache()
        DanmakuRepository.clearDanmakuCache()
    }

    fun evictNetworkCache(context: PlatformContext, throwOnMediaError: Boolean = false) {
        NetworkModule.okHttpClient.cache?.evictAll()
        val mediaResult = PlaybackMediaCacheHooks.clear(context)
        if (throwOnMediaError) mediaResult.getOrThrow()
    }

    suspend fun clearAppMetadata(context: PlatformContext) {
        FollowingCacheStore.clear(context)
        FavoriteFolderCoverCache.clear(context)
        WbiKeyManager.invalidateCache()
        PlaybackCooldownManager.clearAll()
    }

    fun getDirSizeFast(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return try {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } catch (e: Exception) {
            Logger.w(TAG, "Error calculating dir size: ${e.message}")
            0L
        }
    }

    fun clearDirContents(dir: File?): Boolean {
        if (dir == null || !dir.exists()) return true
        return try {
            dir.walkTopDown()
                .filter { it != dir }
                .sortedByDescending { it.absolutePath.length }
                .forEach { check(it.delete() || !it.exists()) { "无法删除缓存文件：${it.name}" } }
            true
        } catch (e: Exception) {
            Logger.w(TAG, "Error clearing directory: ${dir.path}")
            false
        }
    }

    fun clearDirContentsSelective(dir: File?, excludePatterns: List<String>): Boolean {
        if (dir == null || !dir.exists()) return true
        return try {
            dir.walkTopDown()
                .filter { file ->
                    file != dir && excludePatterns.none { pattern ->
                        file.absolutePath.contains(pattern)
                    }
                }
                .sortedByDescending { it.absolutePath.length }
                .forEach { file ->
                    if (!file.isDirectory || file.listFiles()?.isEmpty() == true) {
                        check(file.delete() || !file.exists()) { "无法删除缓存文件：${file.name}" }
                    }
                }
            true
        } catch (e: Exception) {
            Logger.w(TAG, "Error clearing directory selectively: ${dir.path}")
            false
        }
    }
}
