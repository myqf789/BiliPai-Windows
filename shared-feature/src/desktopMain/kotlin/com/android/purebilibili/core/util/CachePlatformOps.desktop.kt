package com.android.purebilibili.core.util

import coil3.PlatformContext as CoilPlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.plugin.feed.PublicContentImageLoader
import java.io.File

@OptIn(ExperimentalCoilApi::class)
internal actual object CachePlatformOps {
    private fun rootCacheDir(context: PlatformContext): File =
        File(AppPaths.cacheDir(context, "")).let { dir ->
            // AppPaths.cacheDir(context, "") returns storageConfig.cacheDir
            dir
        }

    actual fun getCacheBreakdown(context: PlatformContext): CacheUtils.CacheBreakdown {
        val loader = SingletonImageLoader.get(CoilPlatformContext.INSTANCE)
        val imageMemory = loader.memoryCache?.size ?: 0L
        return CacheFileOps.computeSharedBreakdown(
            context = context,
            imageMemoryCache = imageMemory,
            cacheRoots = listOf(rootCacheDir(context)),
        )
    }

    actual suspend fun clearTarget(
        context: PlatformContext,
        target: CacheClearTarget,
        selectedTargets: Set<CacheClearTarget>,
    ) {
        CacheFileOps.clearSharedTarget(
            context = context,
            target = target,
            selectedTargets = selectedTargets,
            clearImageCaches = {
                val loader = SingletonImageLoader.get(CoilPlatformContext.INSTANCE)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                PublicContentImageLoader.clearMemoryCache()
                CacheFileOps.clearDirContents(File(AppPaths.cacheDir(context, "image_cache")))
                CacheFileOps.clearDirContents(File(AppPaths.cacheDir(context, "public_content_images")))
            },
            clearTempDirs = { excludePatterns ->
                check(CacheFileOps.clearDirContentsSelective(rootCacheDir(context), excludePatterns)) {
                    "部分临时文件无法清理"
                }
            },
        )
    }

    actual suspend fun clearImageMemoryCache(context: PlatformContext) {
        SingletonImageLoader.get(CoilPlatformContext.INSTANCE).memoryCache?.clear()
        PublicContentImageLoader.clearMemoryCache()
    }

    actual suspend fun clearImageDiskCache(context: PlatformContext) {
        SingletonImageLoader.get(CoilPlatformContext.INSTANCE).diskCache?.clear()
        CacheFileOps.clearDirContents(File(AppPaths.cacheDir(context, "image_cache")))
        CacheFileOps.clearDirContents(File(AppPaths.cacheDir(context, "public_content_images")))
    }

    actual fun clearPlayUrlAndMemoryCaches() {
        CacheFileOps.clearPlayUrlAndMemoryCaches()
    }

    actual fun evictNetworkCache(context: PlatformContext) {
        CacheFileOps.evictNetworkCache(context)
    }

    actual fun clearTempFilesAndLogs(context: PlatformContext, excludePatterns: List<String>) {
        CacheFileOps.clearDirContentsSelective(rootCacheDir(context), excludePatterns)
        Logger.clearPrivateLogArtifacts(context)
    }

    actual suspend fun clearAppMetadata(context: PlatformContext) {
        CacheFileOps.clearAppMetadata(context)
    }
}
