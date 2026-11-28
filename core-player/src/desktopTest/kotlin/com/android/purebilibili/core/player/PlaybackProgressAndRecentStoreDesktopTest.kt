package com.android.purebilibili.core.player

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.ViewInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

class PlaybackProgressAndRecentStoreDesktopTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `progress manager and recent store persist to portable data dir and reload cleanly`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "core-player-store-test")
        try {
            val config = AppPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            val context = PlatformContext(config)

            val writer = PlaybackProgressManager(accountMidProvider = { 8888L })
            writer.init(context)
            writer.savePosition(bvid = "BV1desktop01", cid = 101L, positionMs = 45_000L, durationMs = 300_000L)
            assertEquals(45_000L, writer.getCachedPosition("BV1desktop01", 101L))
            assertEquals(45_000L, writer.getCachedPosition("BV1desktop01"))

            // Reload a fresh instance from the same portable config dir.
            val reader = PlaybackProgressManager(accountMidProvider = { 8888L })
            reader.init(context)
            assertEquals(45_000L, reader.getCachedPosition("BV1desktop01", 101L))
            assertEquals(45_000L, reader.getCachedPosition("BV1desktop01"))

            // Saving near completion clears persisted progress.
            reader.savePosition(bvid = "BV1desktop01", cid = 101L, positionMs = 295_000L, durationMs = 300_000L)
            assertEquals(0L, reader.getCachedPosition("BV1desktop01", 101L))

            val recent = RecentPlaybackStore(context)
            val info = ViewInfo(
                bvid = "BV1recent01",
                aid = 100L,
                cid = 200L,
                title = "Desktop Test Video",
                pic = "https://i0.hdslb.com/test.jpg",
                owner = Owner(mid = 7L, name = "Tester"),
            )
            recent.save(mid = 8888L, info = info, positionMs = 32_000L, durationMs = 200_000L)
            val items = recent.items(8888L)
            assertEquals(1, items.size)
            assertEquals("BV1recent01", items.first().bvid)
            assertEquals(32, items.first().progress)

            recent.mergeHistory(
                mid = 8888L,
                history = listOf(
                    VideoItem(bvid = "BV1recent01", cid = 200L, progress = -1, duration = 200, view_at = Long.MAX_VALUE),
                    VideoItem(bvid = "BV1recent02", cid = 201L, progress = 50, duration = 300, view_at = 1_700_000_000L),
                ),
            )
            val merged = recent.items(8888L)
            assertEquals(listOf("BV1recent02"), merged.map { it.bvid })

            recent.clear(8888L)
            assertTrue(recent.items(8888L).isEmpty())
            assertTrue(Files.isRegularFile(Paths.get(config.configDir, "video_progress.kv.json")))
            assertTrue(Files.isRegularFile(Paths.get(config.configDir, "tv_recent_playback.kv.json")))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
