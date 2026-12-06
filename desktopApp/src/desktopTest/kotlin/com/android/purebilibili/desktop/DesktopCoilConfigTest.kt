package com.android.purebilibili.desktop

import coil3.Image
import coil3.PlatformContext
import coil3.Uri
import coil3.memory.MemoryCache
import coil3.network.NetworkFetcher
import coil3.size.Precision
import com.android.purebilibili.core.util.BiliImageQualityInterceptor
import org.jetbrains.skia.Canvas
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

class DesktopCoilConfigTest {

    private class FakeCoverImage(
        override val size: Long,
        override val width: Int = 320,
        override val height: Int = 180,
        override val shareable: Boolean = true,
    ) : Image {
        override fun draw(canvas: Canvas) = Unit
    }

    @Test
    fun `8gb pc defaults use 128mb default and 256mb cap with component downsampling`() {
        assertEquals(128L * 1024L * 1024L, DesktopCoilConfig.DEFAULT_MEMORY_CACHE_MAX_BYTES)
        assertEquals(256L * 1024L * 1024L, DesktopCoilConfig.MAX_ALLOWED_MEMORY_CACHE_BYTES)
        assertEquals(64L * 1024L * 1024L, DesktopCoilConfig.DEFAULT_MINIMIZE_RETAIN_BYTES)

        val request = DesktopCoilConfig.downsampledRequest(
            data = "https://i0.hdslb.com/bfs/archive/sample.jpg",
            widthPx = 320,
            heightPx = 180,
        )
        assertEquals(Precision.INEXACT, request.precision)
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `minimize soft-trims without wiping recent covers while explicit clear wipes cache`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-coil-test")
        try {
            val loader = DesktopCoilConfig.buildImageLoader(
                context = PlatformContext.INSTANCE,
                imageCacheDir = tempDir,
            )
            val cache = loader.memoryCache
            assertNotNull(cache)
            cache!!
            assertEquals(DesktopCoilConfig.DEFAULT_MEMORY_CACHE_MAX_BYTES, cache.maxSize)

            // Over-limit request is clamped to 256 MB cap.
            val cappedLoader = DesktopCoilConfig.buildImageLoader(
                context = PlatformContext.INSTANCE,
                imageCacheDir = tempDir,
                memoryCacheMaxBytes = 512L * 1024L * 1024L,
            )
            assertEquals(DesktopCoilConfig.MAX_ALLOWED_MEMORY_CACHE_BYTES, cappedLoader.memoryCache?.maxSize)
            cappedLoader.shutdown()

            // Brief minimize retains cached cover bitmaps under the 64 MB retain threshold.
            val smallCoverKey = MemoryCache.Key("cover-recent")
            cache[smallCoverKey] = MemoryCache.Value(FakeCoverImage(size = 4L * 1024L * 1024L))
            val beforeTrim = DesktopCoilConfig.trimCount()
            val afterTrim = DesktopCoilConfig.trimMemoryCacheOnMinimize(loader)
            assertEquals(beforeTrim + 1, afterTrim)
            assertNotNull(cache[smallCoverKey])
            assertEquals(4L * 1024L * 1024L, cache.size)

            // When cache exceeds retain threshold (64 MB), minimize trims excess without wiping everything.
            val extraCoverKey = MemoryCache.Key("cover-extra")
            cache[extraCoverKey] = MemoryCache.Value(FakeCoverImage(size = 62L * 1024L * 1024L))
            assertTrue(cache.size > DesktopCoilConfig.DEFAULT_MINIMIZE_RETAIN_BYTES)
            DesktopCoilConfig.trimMemoryCacheOnMinimize(loader)
            assertTrue(cache.size <= DesktopCoilConfig.DEFAULT_MINIMIZE_RETAIN_BYTES)
            assertTrue(cache.size > 0L)

            // Explicit clearMemoryCache() wipes all in-memory entries.
            val beforeClear = DesktopCoilConfig.clearCount()
            val afterClear = DesktopCoilConfig.clearMemoryCache(loader)
            assertEquals(beforeClear + 1, afterClear)
            assertEquals(0L, cache.size)
            loader.shutdown()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `buildImageLoader registers BiliImageQualityInterceptor and OkHttpNetworkFetcher factory`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-coil-components-test")
        try {
            val loader = DesktopCoilConfig.buildImageLoader(
                context = PlatformContext.INSTANCE,
                imageCacheDir = tempDir,
            )
            try {
                assertTrue(
                    loader.components.interceptors.any { it is BiliImageQualityInterceptor },
                    "Desktop ImageLoader must register BiliImageQualityInterceptor",
                )
                assertTrue(
                    loader.components.fetcherFactories.any { (factory, targetType) ->
                        factory is NetworkFetcher.Factory && targetType == Uri::class
                    },
                    "Desktop ImageLoader must register OkHttpNetworkFetcher factory for Uri",
                )
            } finally {
                loader.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
