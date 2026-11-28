package com.android.purebilibili.desktop

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import java.nio.file.Path

object DesktopCoilConfig {
    // Bounded to 48-64 MB per AGENTS.md low-overhead redline.
    const val DEFAULT_MEMORY_CACHE_MAX_BYTES: Long = 48L * 1024L * 1024L
    const val DEFAULT_DISK_CACHE_MAX_BYTES: Long = 256L * 1024L * 1024L

    @Volatile
    private var configured = false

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

    fun buildImageLoader(context: PlatformContext, imageCacheDir: Path): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(DEFAULT_MEMORY_CACHE_MAX_BYTES)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(imageCacheDir.toOkioPath())
                    .maxSizeBytes(DEFAULT_DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .crossfade(false)
            .build()
    }

    fun trimMemoryCacheOnMinimize() {
        SingletonImageLoader.get(PlatformContext.INSTANCE).memoryCache?.clear()
    }
}
