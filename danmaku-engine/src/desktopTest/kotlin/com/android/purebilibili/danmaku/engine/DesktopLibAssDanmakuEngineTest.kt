package com.android.purebilibili.danmaku.engine

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopLibAssDanmakuEngineTest {

    @Test
    fun `engine lifecycle rolling window hiding and click capture work without Android dependencies`() {
        val tempDir = Files.createTempDirectory("bilipai-desktop-engine-test")
        try {
            var publishedCount = 0
            var latestContent = ""
            val engine = DesktopLibAssDanmakuEngine(
                initialStyleConfig = DanmakuStyleConfig(
                    resolutionWidth = 1920,
                    resolutionHeight = 1080,
                    scrollDurationMs = 6_000L,
                ),
                cacheDir = tempDir,
                assFileName = "vod_test.ass",
                flushAssToDisk = true,
                onAssTrackUpdated = { path, doc ->
                    publishedCount++
                    latestContent = doc.assContent
                    assertTrue(Files.isRegularFile(path))
                },
            )

            var currentPos = 1_000L
            engine.setPlaybackPositionProvider(PlatformLongSupplier { currentPos })

            val seg1Item = DanmakuItem().apply { danmakuId = 10L; text = "第一段"; showAtTime = 500L }
            val seg2Item = DanmakuItem().apply { danmakuId = 20L; text = "第二段"; showAtTime = 365_000L }

            engine.replaceWindow(
                DanmakuWindow(anchorSegment = 1, segmentIndices = listOf(1), items = listOf(seg1Item)),
                currentPositionMs = 1_000L,
            )
            engine.start(1_000L)
            assertEquals(DanmakuPlaybackState.PLAYING, engine.playbackState)
            assertTrue(publishedCount >= 1)
            assertTrue(latestContent.contains("第一段"))

            // Capture click on seg1Item at t=1_000ms
            var clickedId: Long? = null
            var clickedRect: PlatformRectF? = null
            engine.setOnItemClickListener { item, rect, _ ->
                clickedId = item.danmakuId
                clickedRect = rect
            }
            val placement = engine.currentDocument().placements.single { it.item.danmakuId == 10L }
            val clickX = placement.xAt(1_000L) + placement.widthPx * 0.5f
            val clickY = placement.laneY + placement.heightPx * 0.5f
            val capture = assertNotNull(engine.captureClick(clickX, clickY))
            capture()
            assertEquals(10L, clickedId)
            assertNotNull(clickedRect)
            capture.cancel()

            // Hide seg1Item dynamically
            engine.setHiddenDanmaku(ids = setOf(10L), texts = emptySet())
            assertTrue(!latestContent.contains("第一段"))
            assertNull(engine.captureClick(clickX, clickY))

            // Roll window forward to overlapping segments 1..2
            assertTrue(
                engine.rollWindowForward(
                    DanmakuWindow(anchorSegment = 2, segmentIndices = listOf(1, 2), items = listOf(seg1Item, seg2Item))
                )
            )
            assertTrue(latestContent.contains("第二段"))
            assertEquals(1L, engine.diagnostics.replaceWindowCount)
            assertEquals(1L, engine.diagnostics.appendBatchCount)

            engine.pause()
            assertEquals(DanmakuPlaybackState.PAUSED, engine.playbackState)
            engine.close()
            assertEquals(DanmakuPlaybackState.CLOSED, engine.playbackState)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
