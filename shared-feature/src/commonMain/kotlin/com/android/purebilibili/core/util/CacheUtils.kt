package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.PlatformTime
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class CacheClearTarget {
    PLAYBACK_QUALITY,
    NETWORK,
    IMAGE_PREVIEW,
    SUBTITLE_DANMAKU,
    TEMP_FILES_AND_LOGS,
    APP_METADATA,
}

/** 保持清理顺序；只有操作实际返回后才发布该类别的完成进度。 */
suspend fun runCacheClearSteps(
    targets: Set<CacheClearTarget>,
    onProgress: suspend (CacheUtils.CleanupProgress) -> Unit,
    clear: suspend (CacheClearTarget) -> Unit,
) {
    val ordered = listOf(
        CacheClearTarget.IMAGE_PREVIEW,
        CacheClearTarget.PLAYBACK_QUALITY,
        CacheClearTarget.SUBTITLE_DANMAKU,
        CacheClearTarget.NETWORK,
        CacheClearTarget.TEMP_FILES_AND_LOGS,
        CacheClearTarget.APP_METADATA,
    ).filter { it in targets }
    ordered.forEachIndexed { index, target ->
        currentCoroutineContext().ensureActive()
        onProgress(CacheUtils.CleanupProgress(index, ordered.size, target))
        clear(target)
        currentCoroutineContext().ensureActive()
        onProgress(CacheUtils.CleanupProgress(index + 1, ordered.size, target))
    }
}

fun shouldAutomaticallyClearCache(
    interval: SettingsManager.AutoCacheClearInterval,
    lastClearAtMillis: Long,
    nowMillis: Long,
    reclaimableDiskBytes: Long,
    thresholdBytes: Long,
): Boolean {
    val intervalDue = interval != SettingsManager.AutoCacheClearInterval.NEVER &&
        (lastClearAtMillis <= 0L || nowMillis - lastClearAtMillis >= interval.days * 24L * 60L * 60L * 1000L)
    val thresholdReached = thresholdBytes > 0L && reclaimableDiskBytes >= thresholdBytes
    return intervalDue || thresholdReached
}

internal expect object CachePlatformOps {
    fun getCacheBreakdown(context: PlatformContext): CacheUtils.CacheBreakdown
    suspend fun clearTarget(context: PlatformContext, target: CacheClearTarget, selectedTargets: Set<CacheClearTarget>)
    suspend fun clearImageMemoryCache(context: PlatformContext)
    suspend fun clearImageDiskCache(context: PlatformContext)
    fun clearPlayUrlAndMemoryCaches()
    fun evictNetworkCache(context: PlatformContext)
    fun clearTempFilesAndLogs(context: PlatformContext, excludePatterns: List<String>)
    suspend fun clearAppMetadata(context: PlatformContext)
}

/**
 * 缓存工具类 - 跨端统一实现
 */
object CacheUtils {

    private const val TAG = "CacheUtils"
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    suspend fun clearCacheAutomaticallyIfDue(
        context: PlatformContext,
        nowMillis: Long = PlatformTime.currentTimeMillis(),
    ): Boolean {
        val interval = SettingsManager.getAutoCacheClearInterval(context).first()
        val thresholdGb = SettingsManager.getAutoCacheClearThresholdGb(context).first()
        val lastClearAt = SettingsManager.getLastAutoCacheClearAt(context)
        val intervalDue = interval != SettingsManager.AutoCacheClearInterval.NEVER &&
            (lastClearAt <= 0L || nowMillis - lastClearAt >= interval.days * DAY_MILLIS)
        val thresholdBytes = thresholdGb.toLong() * 1024L * 1024L * 1024L
        val reclaimableDiskBytes = getCacheBreakdown(context).reclaimableDiskSize
        val thresholdReached = reclaimableDiskBytes >= thresholdBytes
        if (!shouldAutomaticallyClearCache(
                interval = interval,
                lastClearAtMillis = lastClearAt,
                nowMillis = nowMillis,
                reclaimableDiskBytes = reclaimableDiskBytes,
                thresholdBytes = thresholdBytes,
            )
        ) return false
        PlatformLog.d(
            TAG,
            "Auto cache clear triggered: intervalDue=$intervalDue, " +
                "thresholdReached=$thresholdReached, diskBytes=$reclaimableDiskBytes, " +
                "thresholdGb=$thresholdGb",
        )
        val result = clearCache(context, CacheClearTarget.entries.toSet())
        if (result.isSuccess) SettingsManager.setLastAutoCacheClearAt(context, nowMillis)
        return result.isSuccess
    }

    /** 缓存详情数据类 */
    data class CacheBreakdown(
        val imageDiskCache: Long = 0L,
        val imageMemoryCache: Long = 0L,
        val httpCache: Long = 0L,
        val playbackMediaCache: Long = 0L,
        val otherCache: Long = 0L,
        val playUrlMemoryCache: Long = 0L,
        val subtitleDanmakuMemoryCache: Long = 0L,
    ) {
        val imageCache: Long get() = imageDiskCache + imageMemoryCache
        val memoryCache: Long get() = imageMemoryCache + playUrlMemoryCache + subtitleDanmakuMemoryCache
        val networkCache: Long get() = httpCache + playbackMediaCache
        /** 与清理操作一致的、实际可回收磁盘字节数；不混入运行时内存估算。 */
        val reclaimableDiskSize: Long get() = imageDiskCache + networkCache + otherCache
        val totalSize: Long get() = reclaimableDiskSize + memoryCache

        fun format(): String = formatByteSize(reclaimableDiskSize.toDouble())

        fun formatBreakdown(): String = buildString {
            append("图片: ${formatByteSize(imageCache.toDouble())}")
            append(" | 网络: ${formatByteSize(networkCache.toDouble())}")
            append(" | 其他: ${formatByteSize(otherCache.toDouble())}")
            if (memoryCache > 0) {
                append(" | 内存: ${formatByteSize(memoryCache.toDouble())}")
            }
        }
    }

    suspend fun getTotalCacheSize(context: PlatformContext): String = withContext(Dispatchers.IO) {
        getCacheBreakdown(context).format()
    }

    suspend fun getCacheBreakdown(context: PlatformContext): CacheBreakdown = withContext(Dispatchers.IO) {
        CachePlatformOps.getCacheBreakdown(context)
    }

    suspend fun clearAllCache(context: PlatformContext): Result<Unit> = withContext(Dispatchers.IO) {
        clearCache(context, CacheClearTarget.entries.toSet())
    }

    /** 已完成的清理类别数；不将估算字节数当作删除进度。回调在调用方指定的调度器上执行。 */
    data class CleanupProgress(
        val completedTargets: Int,
        val totalTargets: Int,
        val target: CacheClearTarget,
    )

    suspend fun clearCache(
        context: PlatformContext,
        targets: Set<CacheClearTarget>,
        onProgress: suspend (CleanupProgress) -> Unit = {},
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            runCacheClearSteps(targets, onProgress) { target ->
                CachePlatformOps.clearTarget(context, target, targets)
            }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            PlatformLog.e(TAG, "Error clearing cache", error)
            Result.failure(error)
        }
    }

    fun clearAllCacheWithProgress(context: PlatformContext): Flow<ClearProgress> = flow {
        emit(ClearProgress(0, "正在清除内存缓存..."))
        CachePlatformOps.clearImageMemoryCache(context)
        CachePlatformOps.clearPlayUrlAndMemoryCaches()
        emit(ClearProgress(20, "内存缓存已清除"))

        emit(ClearProgress(30, "正在清除图片缓存..."))
        CachePlatformOps.clearImageDiskCache(context)
        emit(ClearProgress(50, "图片缓存已清除"))

        emit(ClearProgress(60, "正在清除网络缓存..."))
        runCatching { CachePlatformOps.evictNetworkCache(context) }
        emit(ClearProgress(70, "网络缓存已清除"))

        emit(ClearProgress(80, "正在清除临时文件..."))
        CachePlatformOps.clearTempFilesAndLogs(context, listOf("image_cache", "okhttp", "playback_media_cache"))
        emit(ClearProgress(90, "临时文件已清除"))

        CachePlatformOps.clearAppMetadata(context)
        emit(ClearProgress(100, "清理完成"))
    }.flowOn(Dispatchers.IO)

    data class ClearProgress(
        val percent: Int,
        val message: String,
    )

    data class ClearProgressV2(
        val cleared: Long,
        val total: Long,
        val isComplete: Boolean,
        val message: String,
    ) {
        fun formatCleared(): String = formatByteSize(cleared.toDouble())
    }

    fun clearAllCacheWithProgressV2(context: PlatformContext): Flow<ClearProgressV2> = flow {
        val breakdown = getCacheBreakdown(context)
        val totalSize = breakdown.totalSize
        var clearedSize = 0L

        emit(ClearProgressV2(0, totalSize, false, "正在清除内存缓存..."))
        val memorySize = breakdown.memoryCache
        CachePlatformOps.clearImageMemoryCache(context)
        CachePlatformOps.clearPlayUrlAndMemoryCaches()
        clearedSize += memorySize
        emit(ClearProgressV2(clearedSize, totalSize, false, "内存缓存已清除"))
        delay(100)

        emit(ClearProgressV2(clearedSize, totalSize, false, "正在清除图片缓存..."))
        val imageSize = breakdown.imageCache
        CachePlatformOps.clearImageDiskCache(context)
        clearedSize += imageSize
        emit(ClearProgressV2(clearedSize, totalSize, false, "图片缓存已清除"))
        delay(100)

        emit(ClearProgressV2(clearedSize, totalSize, false, "正在清除网络缓存..."))
        val httpSize = breakdown.networkCache
        runCatching { CachePlatformOps.evictNetworkCache(context) }
        clearedSize += httpSize
        emit(ClearProgressV2(clearedSize, totalSize, false, "网络缓存已清除"))
        delay(100)

        emit(ClearProgressV2(clearedSize, totalSize, false, "正在清除临时文件..."))
        val otherSize = breakdown.otherCache
        CachePlatformOps.clearTempFilesAndLogs(context, listOf("image_cache", "okhttp", "playback_media_cache"))
        clearedSize += otherSize
        emit(ClearProgressV2(clearedSize, totalSize, false, "临时文件已清除"))
        delay(100)

        CachePlatformOps.clearAppMetadata(context)
        emit(ClearProgressV2(totalSize, totalSize, true, "清理完成"))
    }.flowOn(Dispatchers.IO)
}

private fun formatByteSize(size: Double): String {
    val kiloByte = size / 1024.0
    if (kiloByte < 1.0) return "0 KB"
    val megaByte = kiloByte / 1024.0
    if (megaByte < 1.0) return "${formatDecimal1(kiloByte)} KB"
    val gigaByte = megaByte / 1024.0
    if (gigaByte < 1.0) return "${formatDecimal1(megaByte)} MB"
    return "${formatDecimal2(gigaByte)} GB"
}

private fun formatDecimal1(value: Double): String {
    val tenths = (value * 10.0).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}

private fun formatDecimal2(value: Double): String {
    val hundredths = (value * 100.0).roundToInt()
    val frac = hundredths % 100
    val fracStr = if (frac < 10) "0$frac" else "$frac"
    return "${hundredths / 100}.$fracStr"
}
