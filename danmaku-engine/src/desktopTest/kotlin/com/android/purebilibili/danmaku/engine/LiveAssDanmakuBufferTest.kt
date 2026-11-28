package com.android.purebilibili.danmaku.engine

import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveAssDanmakuBufferTest {

    @Test
    fun `incremental append immediate send pruneBefore and atomic file flush work end to end`() {
        val tempRoot = Files.createTempDirectory("bilipai-danmaku-buffer-test")
        try {
            val cacheDir = tempRoot.resolve("data").resolve("cache").resolve("danmaku")
            val buffer = LiveAssDanmakuBuffer(
                cacheDir = cacheDir,
                maxBufferedItems = 100,
                initialConfig = DanmakuStyleConfig(
                    resolutionWidth = 1280,
                    resolutionHeight = 720,
                    scrollDurationMs = 5_000L,
                    pinnedDurationMs = 3_000L,
                ),
            )

            buffer.append(
                listOf(
                    DanmakuItem().apply { danmakuId = 1L; text = "直播欢迎"; showAtTime = 1_000L },
                    DanmakuItem().apply { danmakuId = 2L; text = "666"; showAtTime = 8_000L },
                )
            )
            buffer.appendImmediate(
                DanmakuItem().apply { danmakuId = 3L; text = "我发的弹幕"; isSelf = true },
                currentPositionMs = 9_000L,
            )

            val assPath = buffer.flushToFile("live_room_100.ass")
            assertTrue(Files.isRegularFile(assPath))
            assertEquals(cacheDir.toAbsolutePath().normalize(), assPath.parent)
            val content = Files.readString(assPath)
            assertTrue(content.contains("直播欢迎"))
            assertTrue(content.contains("666"))
            assertTrue(content.contains("我发的弹幕"))

            // Hit-test user-sent danmaku at midpoint
            val userPlacement = buffer.buildDocument().placements.single { it.item.danmakuId == 3L }
            assertEquals(9_000L, userPlacement.startMs)
            val hitX = userPlacement.xAt(11_500L) + userPlacement.widthPx * 0.5f
            val hitY = userPlacement.laneY + userPlacement.heightPx * 0.5f
            val hits = buffer.hitTest(hitX / 1280f, hitY / 720f, 11_500L)
            assertEquals(listOf(3L), hits.map { it.danmakuId })

            // Prune at 12_000ms: item 1 (1000..6000) expired, items 2 & 3 (end >= 13000) remain
            val pruned = buffer.pruneBefore(12_000L)
            assertEquals(1, pruned)
            val updatedPath = buffer.flushToFile("live_room_100.ass")
            val updatedContent = Files.readString(updatedPath)
            assertFalse(updatedContent.contains("直播欢迎"))
            assertTrue(updatedContent.contains("666"))
            assertTrue(updatedContent.contains("我发的弹幕"))
        } finally {
            tempRoot.toFile().deleteRecursively()
        }
    }

    @Test
    fun `defaultDanmakuCacheDir resolves under data cache danmaku and never under AppData`() {
        val resolved = LiveAssDanmakuBuffer.defaultDanmakuCacheDir(
            overrideDataDir = null,
            jpackageAppPath = null,
            workingDir = Paths.get("E:\\Bilipai"),
        )
        val expected = Paths.get("E:\\Bilipai\\data\\cache\\danmaku").toAbsolutePath().normalize()
        assertEquals(expected, resolved)
        assertFalse(resolved.toString().contains("AppData", ignoreCase = true))
    }
}
