package com.android.purebilibili.desktop

import coil3.EventListener
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.util.BiliImageQualityInterceptor
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger

object DesktopCoilConfig {
    // 8 GB+ PC friendly memory cache defaults (128 MB default, 256 MB cap) with component pixel downsampling.
    const val DEFAULT_MEMORY_CACHE_MAX_BYTES: Long = 128L * 1024L * 1024L
    const val MAX_ALLOWED_MEMORY_CACHE_BYTES: Long = 256L * 1024L * 1024L
    const val DEFAULT_MINIMIZE_RETAIN_BYTES: Long = 64L * 1024L * 1024L
    const val DEFAULT_DISK_CACHE_MAX_BYTES: Long = 256L * 1024L * 1024L

    @Volatile
    private var configured = false

    private val trimInvocations = AtomicInteger(0)
    private val clearInvocations = AtomicInteger(0)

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

    private val imageCallFactory: OkHttpClient by lazy {
        NetworkModule.okHttpClient.newBuilder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 32
                    maxRequestsPerHost = 16
                }
            )
            .build()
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
            .components {
                add(BiliImageQualityInterceptor())
                add(OkHttpNetworkFetcherFactory(callFactory = { imageCallFactory }))
            }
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
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            // Allow component-dimension downsampling to keep decoded bitmaps compact on Win10.
            .precision(Precision.INEXACT)
            .crossfade(false)
            .eventListener(
                object : EventListener() {
                    override fun onError(request: ImageRequest, result: ErrorResult) {
                        PlatformLog.w("DesktopCoil", "Image load failed: ${request.data}", result.throwable)
                    }
                }
            )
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

    /**
     * Soft-trims excess memory cache on window minimize without wiping recently viewed cover
     * bitmaps, avoiding thumbnail reload flicker on quick window restore.
     */
    fun trimMemoryCacheOnMinimize(): Int = trimMemoryCacheOnMinimize(
        imageLoader = if (configured) {
            runCatching { SingletonImageLoader.get(PlatformContext.INSTANCE) }.getOrNull()
        } else {
            null
        },
    )

    fun trimMemoryCacheOnMinimize(imageLoader: ImageLoader?): Int {
        val count = trimInvocations.incrementAndGet()
        val memoryCache = imageLoader?.memoryCache
        if (memoryCache != null) {
            runCatching {
                val retainBytes = maxOf(DEFAULT_MINIMIZE_RETAIN_BYTES, memoryCache.maxSize / 2L)
                    .coerceAtMost(memoryCache.maxSize)
                memoryCache.trimToSize(retainBytes)
            }
        }
        return count
    }

    /** Explicitly wipes all in-memory decoded bitmaps when a full cache clear is triggered. */
    fun clearMemoryCache(): Int = clearMemoryCache(
        imageLoader = if (configured) {
            runCatching { SingletonImageLoader.get(PlatformContext.INSTANCE) }.getOrNull()
        } else {
            null
        },
    )

    fun clearMemoryCache(imageLoader: ImageLoader?): Int {
        val count = clearInvocations.incrementAndGet()
        runCatching {
            imageLoader?.memoryCache?.clear()
        }
        return count
    }

    internal fun trimCount(): Int = trimInvocations.get()

    internal fun clearCount(): Int = clearInvocations.get()
}
