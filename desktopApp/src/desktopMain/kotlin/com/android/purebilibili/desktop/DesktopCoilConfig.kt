package com.android.purebilibili.desktop

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger

object DesktopCoilConfig {
    // Bounded to 48-64 MB per AGENTS.md low-overhead redline.
    const val DEFAULT_MEMORY_CACHE_MAX_BYTES: Long = 48L * 1024L * 1024L
    const val MAX_ALLOWED_MEMORY_CACHE_BYTES: Long = 64L * 1024L * 1024L
    const val DEFAULT_DISK_CACHE_MAX_BYTES: Long = 256L * 1024L * 1024L

    @Volatile
    private var configured = false

    private val trimInvocations = AtomicInteger(0)

    fun configure(imageCacheDir: Path) {
        if (configured) return
        synchronized(this) {
            if (configured) return
            Files.createDirectories(imageCacheDir)
            SingletonImageLoader.setSafe { context ->
                buildImageLoader(context, imageCacheDir)
            }
            configured = true
        }
    }

    fun buildImageLoader(
        context: PlatformContext,
        imageCacheDir: Path,
        memoryCacheMaxBytes: Long = DEFAULT_MEMORY_CACHE_MAX_BYTES,
    ): ImageLoader {
        val boundedMemoryBytes = memoryCacheMaxBytes.coerceIn(
            16L * 1024L * 1024L,
            MAX_ALLOWED_MEMORY_CACHE_BYTES,
        )
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(boundedMemoryBytes)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(imageCacheDir.toOkioPath())
                    .maxSizeBytes(DEFAULT_DISK_CACHE_MAX_BYTES)
                    .build()
            }
            // Allow component-dimension downsampling to keep decoded bitmaps compact on Win10.
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }

    fun downsampledRequest(
        data: Any?,
        widthPx: Int,
        heightPx: Int,
        context: PlatformContext = PlatformContext.INSTANCE,
    ): ImageRequest {
        val safeW = widthPx.coerceIn(32, 1920)
        val safeH = heightPx.coerceIn(32, 1080)
        return ImageRequest.Builder(context)
            .data(data)
            .size(safeW, safeH)
            .precision(Precision.INEXACT)
            .build()
    }

    fun trimMemoryCacheOnMinimize(): Int {
        val count = trimInvocations.incrementAndGet()
        if (configured) {
            runCatching {
                SingletonImageLoader.get(PlatformContext.INSTANCE).memoryCache?.clear()
            }
        }
        return count
    }

    internal fun trimCount(): Int = trimInvocations.get()
}
