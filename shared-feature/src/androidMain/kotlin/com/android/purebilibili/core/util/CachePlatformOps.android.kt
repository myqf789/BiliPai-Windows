package com.android.purebilibili.core.util

import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import com.android.purebilibili.core.platform.PlatformContext

@OptIn(ExperimentalCoilApi::class)
internal actual object CachePlatformOps {
    actual fun getCacheBreakdown(context: PlatformContext): CacheUtils.CacheBreakdown {
        val imageMemory = context.imageLoader.memoryCache?.size ?: 0L
        return CacheFileOps.computeSharedBreakdown(
            context = context,
            imageMemoryCache = imageMemory,
            cacheRoots = listOf(context.cacheDir),
            extraDirs = listOf(context.externalCacheDir),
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
                context.imageLoader.memoryCache?.clear()
                context.imageLoader.diskCache?.clear()
            },
            clearTempDirs = { excludePatterns ->
                context.cacheDir?.let { cacheDir ->
                    check(CacheFileOps.clearDirContentsSelective(cacheDir, excludePatterns)) { "部分临时文件无法清理" }
                }
                context.externalCacheDir?.let { extDir ->
                    check(CacheFileOps.clearDirContents(extDir)) { "部分外部缓存无法清理" }
                }
            },
        )
    }

    actual suspend fun clearImageMemoryCache(context: PlatformContext) {
        context.imageLoader.memoryCache?.clear()
    }

    actual suspend fun clearImageDiskCache(context: PlatformContext) {
        context.imageLoader.diskCache?.clear()
    }

    actual fun clearPlayUrlAndMemoryCaches() {
        CacheFileOps.clearPlayUrlAndMemoryCaches()
    }

    actual fun evictNetworkCache(context: PlatformContext) {
        CacheFileOps.evictNetworkCache(context)
    }

    actual fun clearTempFilesAndLogs(context: PlatformContext, excludePatterns: List<String>) {
        CacheFileOps.clearDirContentsSelective(context.cacheDir, excludePatterns)
        CacheFileOps.clearDirContents(context.externalCacheDir)
        Logger.clearPrivateLogArtifacts(context)
    }

    actual suspend fun clearAppMetadata(context: PlatformContext) {
        CacheFileOps.clearAppMetadata(context)
    }
}
