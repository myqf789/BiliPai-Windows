package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.extractRepresentativeColor
import com.android.purebilibili.feature.common.loadCoilSampleArgbBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal const val COVER_COLOR_EXTRACTION_PARALLELISM = 2

@Immutable
internal class CoverCardSurface(
    val color: Color?,
    val blurredCover: ImageBitmap,
)

object VideoCardCoverColorStore {
    const val MAX_CACHE_SIZE = 512

    private data class SurfaceKey(val cover: String, val includeTint: Boolean)

    private val cacheLock = Mutex()
    private val surfaceCache = LinkedHashMap<SurfaceKey, CoverCardSurface>(MAX_CACHE_SIZE + 16, 0.75f, true)
    private val blurredCache = LinkedHashMap<String, ImageBitmap>(MAX_CACHE_SIZE + 16, 0.75f, true)
    private val inFlight = mutableMapOf<SurfaceKey, CompletableDeferred<CoverCardSurface?>>()
    private val extractionPermits = Semaphore(COVER_COLOR_EXTRACTION_PARALLELISM)

    private fun putSurfaceLocked(key: SurfaceKey, value: CoverCardSurface) {
        surfaceCache[key] = value
        while (surfaceCache.size > MAX_CACHE_SIZE) {
            val eldest = surfaceCache.entries.firstOrNull()?.key ?: break
            surfaceCache.remove(eldest)
        }
    }

    private fun putBlurredLocked(cover: String, value: ImageBitmap) {
        blurredCache[cover] = value
        while (blurredCache.size > MAX_CACHE_SIZE) {
            val eldest = blurredCache.entries.firstOrNull()?.key ?: break
            blurredCache.remove(eldest)
        }
    }

    internal fun getCachedSurface(cacheKey: String, includeTint: Boolean = true): CoverCardSurface? {
        if (cacheKey.isBlank()) return null
        if (!cacheLock.tryLock()) return null
        return try {
            surfaceCache[SurfaceKey(cacheKey, includeTint)]
        } finally {
            cacheLock.unlock()
        }
    }

    suspend fun extractColor(
        context: PlatformContext,
        cacheKey: String,
        coverUrl: String,
    ): Color? {
        if (cacheKey.isBlank() || coverUrl.isBlank()) return null
        val surfaceKey = SurfaceKey(cacheKey, includeTint = true)
        cacheLock.withLock {
            surfaceCache[surfaceKey]?.color?.let { return it }
        }
        val diskHit = withContext(Dispatchers.IO) {
            VideoCardCoverColorDiskCache.get(context, cacheKey)
        }
        if (diskHit != null) return diskHit
        return extractSurface(context = context, cacheKey = cacheKey, coverUrl = coverUrl, includeTint = true)?.color
    }

    internal suspend fun extractSurface(
        context: PlatformContext,
        cacheKey: String,
        coverUrl: String,
        includeTint: Boolean = true,
    ): CoverCardSurface? {
        if (cacheKey.isBlank() || coverUrl.isBlank()) return null
        val surfaceKey = SurfaceKey(cacheKey, includeTint)
        cacheLock.withLock {
            surfaceCache[surfaceKey]?.let { return it }
        }

        while (true) {
            val claim = CompletableDeferred<CoverCardSurface?>()
            var isLeader = false
            val existing = cacheLock.withLock {
                surfaceCache[surfaceKey]?.let { return it }
                val prev = inFlight[surfaceKey]
                if (prev == null) {
                    inFlight[surfaceKey] = claim
                    isLeader = true
                    null
                } else {
                    prev
                }
            }
            if (!isLeader && existing != null) {
                val shared = try {
                    existing.await()
                } catch (_: CancellationException) {
                    null
                }
                if (shared != null || existing.isCompleted) {
                    return shared
                }
                continue
            }

            try {
                val surface = extractionPermits.withPermit {
                    extractUncachedSurface(
                        context = context.appScopeContext(),
                        surfaceKey = surfaceKey,
                        coverUrl = coverUrl,
                    )
                }
                if (surface != null) {
                    cacheLock.withLock {
                        putSurfaceLocked(surfaceKey, surface)
                        putBlurredLocked(surfaceKey.cover, surface.blurredCover)
                    }
                }
                claim.complete(surface)
                return surface
            } catch (cancelled: CancellationException) {
                claim.cancel(cancelled)
                throw cancelled
            } catch (_: Throwable) {
                claim.complete(null)
                return null
            } finally {
                cacheLock.withLock {
                    if (inFlight[surfaceKey] === claim) {
                        inFlight.remove(surfaceKey)
                    }
                }
            }
        }
    }

    private suspend fun extractUncachedSurface(
        context: PlatformContext,
        surfaceKey: SurfaceKey,
        coverUrl: String,
    ): CoverCardSurface? {
        val sample: RasterPixelBuffer = loadCoilSampleArgbBuffer(
            context = context,
            url = coverUrl,
            diskCacheKey = surfaceKey.cover,
            sampleWidth = 96,
            sampleHeight = 96,
        ) ?: return null

        return withContext(Dispatchers.Default) {
            val color = if (surfaceKey.includeTint) {
                VideoCardCoverColorDiskCache.get(context, surfaceKey.cover)
                    ?: extractRepresentativeColor(sample)?.also { extracted ->
                        VideoCardCoverColorDiskCache.put(context, surfaceKey.cover, extracted)
                    }
            } else {
                null
            }
            val cachedBlurred = cacheLock.withLock { blurredCache[surfaceKey.cover] }
            val blurred = cachedBlurred ?: createBlurredCardImage(sample)
            CoverCardSurface(color = color, blurredCover = blurred)
        }
    }

    fun clear() {
        if (cacheLock.tryLock()) {
            try {
                surfaceCache.clear()
                blurredCache.clear()
            } finally {
                cacheLock.unlock()
            }
        }
    }

    fun trimToSize(maxSize: Int) {
        val limit = maxSize.coerceAtLeast(0)
        if (cacheLock.tryLock()) {
            try {
                while (surfaceCache.size > limit) {
                    val eldest = surfaceCache.entries.firstOrNull()?.key ?: break
                    surfaceCache.remove(eldest)
                }
                while (blurredCache.size > limit) {
                    val eldest = blurredCache.entries.firstOrNull()?.key ?: break
                    blurredCache.remove(eldest)
                }
            } finally {
                cacheLock.unlock()
            }
        }
    }
}
