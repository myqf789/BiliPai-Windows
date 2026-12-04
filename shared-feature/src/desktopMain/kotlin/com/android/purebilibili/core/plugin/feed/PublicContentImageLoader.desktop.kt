package com.android.purebilibili.core.plugin.feed

import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.maxBitmapSize
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.ui.components.biliImagePlaceholders
import okio.Path.Companion.toPath

actual object PublicContentImageLoader {
    private const val FEED_MEMORY_CACHE_MAX_BYTES = 16L * 1024 * 1024
    private const val LINK_PREVIEW_MEMORY_CACHE_MAX_BYTES = 8L * 1024 * 1024

    @Volatile private var instance: ImageLoader? = null
    @Volatile private var previewInstance: ImageLoader? = null

    actual fun forLinkPreview(context: PlatformContext): ImageLoader = previewInstance ?: synchronized(this) {
        val appContext = context.appScopeContext()
        previewInstance ?: ImageLoader.Builder(appContext)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { publicLinkPreviewHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(LINK_PREVIEW_MEMORY_CACHE_MAX_BYTES)
                    .build()
            }
            .diskCache(null)
            .maxBitmapSize(coil3.size.Size(1280, 1280))
            .build().also { previewInstance = it }
    }

    actual fun get(context: PlatformContext): ImageLoader = instance ?: synchronized(this) {
        val appContext = context.appScopeContext()
        val cacheDirPath = AppPaths.cacheDir(appContext, "public_content_images").toPath()
        instance ?: ImageLoader.Builder(appContext)
            .biliImagePlaceholders(appContext)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { publicContentImageHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(FEED_MEMORY_CACHE_MAX_BYTES)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDirPath)
                    .maxSizeBytes(30L * 1024 * 1024)
                    .build()
            }
            .maxBitmapSize(coil3.size.Size(2560, 2560))
            .build().also { instance = it }
    }

    actual fun trimMemory(clear: Boolean) {
        listOfNotNull(instance, previewInstance).forEach { loader ->
            loader.memoryCache?.apply {
                if (clear) clear() else trimToSize(size / 2)
            }
        }
    }

    actual fun clearMemoryCache() {
        trimMemory(clear = true)
    }
}
