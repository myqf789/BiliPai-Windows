package com.android.purebilibili.danmaku.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DanmakuSpatialIndexTest {

    @Test
    fun `hitTest accurately tracks moving scroll reverse and fixed danmakus`() {
        val scrollItem = DanmakuItem().apply { danmakuId = 1L; text = "Scroll"; showAtTime = 1_000L; layerType = DANMAKU_LAYER_SCROLL }
        val reverseItem = DanmakuItem().apply { danmakuId = 2L; text = "Reverse"; showAtTime = 1_000L; layerType = DANMAKU_LAYER_REVERSE }
        val topItem = DanmakuItem().apply { danmakuId = 3L; text = "Top"; showAtTime = 2_000L; layerType = DANMAKU_LAYER_TOP }
        val bottomItem = DanmakuItem().apply { danmakuId = 4L; text = "Bottom"; showAtTime = 2_000L; layerType = DANMAKU_LAYER_BOTTOM }

        val config = DanmakuStyleConfig(
            resolutionWidth = 1000,
            resolutionHeight = 500,
            scrollDurationMs = 5_000L,
            pinnedDurationMs = 4_000L,
            baseFontSizePx = 40f,
            lineHeightMultiplier = 1.25f,
            displayAreaRatio = 1.0f,
        )

        val doc = AssDanmakuGenerator.generate(listOf(scrollItem, reverseItem, topItem, bottomItem), config)
        val index = doc.spatialIndex

        // Verify scroll placement at 25% progress (right side of viewport, separated from reverse-scroll)
        val scrollPlacement = doc.placements.single { it.item.danmakuId == 1L }
        val quarterTime = scrollPlacement.startMs + (scrollPlacement.endMs - scrollPlacement.startMs) / 4L
        val quarterX = scrollPlacement.xAt(quarterTime) + scrollPlacement.widthPx * 0.5f
        val quarterY = scrollPlacement.laneY + scrollPlacement.heightPx * 0.5f
        val scrollHits = index.hitTest(quarterX / 1000f, quarterY / 500f, quarterTime)
        assertEquals(listOf(1L), scrollHits.map { it.danmakuId })

        // At exact midpoint t=3500ms, fixed top (#3), reverse (#2), and scroll (#1) all intersect at center (0.5f, lane 0)
        // Fixed item (#3) must be ordered first (topmost layer)
        val midTime = (scrollPlacement.startMs + scrollPlacement.endMs) / 2L
        val midHits = index.hitTest(0.5f, quarterY / 500f, midTime)
        assertEquals(listOf(3L, 2L, 1L), midHits.map { it.danmakuId })

        // Miss before start and at/after end
        assertTrue(index.hitTest(quarterX / 1000f, quarterY / 500f, scrollPlacement.startMs - 1L).isEmpty())
        assertTrue(index.hitTest(quarterX / 1000f, quarterY / 500f, scrollPlacement.endMs).isEmpty())

        // Verify reverse-scroll moves left-to-right and hits independently at 75% progress
        val revPlacement = doc.placements.single { it.item.danmakuId == 2L }
        val revQuarterTime = revPlacement.startMs + (revPlacement.endMs - revPlacement.startMs) / 4L
        val revThreeQuarterTime = revPlacement.startMs + (revPlacement.endMs - revPlacement.startMs) * 3L / 4L
        assertTrue(revPlacement.xAt(revThreeQuarterTime) > revPlacement.xAt(revQuarterTime))
        val revHitX = revPlacement.xAt(revThreeQuarterTime) + revPlacement.widthPx * 0.5f
        val revHitY = revPlacement.laneY + revPlacement.heightPx * 0.5f
        assertEquals(listOf(2L), index.hitTest(revHitX / 1000f, revHitY / 500f, revThreeQuarterTime).map { it.danmakuId })

        // Verify fixed top & bottom items independently at t=2100ms (when scroll/reverse are near outer edges)
        val topPlacement = doc.placements.single { it.item.danmakuId == 3L }
        val topHit = index.hitTest(0.5f, (topPlacement.laneY + topPlacement.heightPx * 0.5f) / 500f, 2_100L)
        assertEquals(listOf(3L), topHit.map { it.danmakuId })

        val bottomPlacement = doc.placements.single { it.item.danmakuId == 4L }
        val bottomHit = index.hitTest(0.5f, (bottomPlacement.laneY + bottomPlacement.heightPx * 0.5f) / 500f, 2_100L)
        assertEquals(listOf(4L), bottomHit.map { it.danmakuId })

        // Out-of-range coordinates return empty
        assertTrue(index.hitTest(-0.1f, 0.5f, 3_500L).isEmpty())
        assertTrue(index.hitTest(1.1f, 0.5f, 3_500L).isEmpty())
    }

    @Test
    fun `hitTest handles dense multi-thousand placement timeline accurately and prioritizes top layer`() {
        val placements = ArrayList<AssDanmakuPlacement>(5_000)
        repeat(5_000) { i ->
            val lane = i % 10
            val laneY = 12f + lane * 60f
            val start = (i / 10) * 1_000L
            placements.add(
                AssDanmakuPlacement(
                    item = DanmakuItem().apply { danmakuId = i.toLong() + 1L; text = "Item$i" },
                    startMs = start,
                    endMs = start + 800L,
                    laneY = laneY,
                    widthPx = 180f,
                    heightPx = 44f,
                    xStart = 1920f,
                    xEnd = -180f,
                    isScroll = true,
                    resolutionWidth = 1920,
                    resolutionHeight = 1080,
                )
            )
        }
        // Add a fixed top item overlapping lane 2 at t=250_400ms
        val fixedOverlap = AssDanmakuPlacement(
            item = DanmakuItem().apply { danmakuId = 99_999L; text = "PinnedTop" },
            startMs = 250_000L,
            endMs = 254_000L,
            laneY = 12f + 2 * 60f,
            widthPx = 300f,
            heightPx = 44f,
            xStart = 810f,
            xEnd = 810f,
            isScroll = false,
            resolutionWidth = 1920,
            resolutionHeight = 1080,
        )
        placements.add(fixedOverlap)

        val index = DanmakuSpatialIndex(placements, 1920, 1080)
        val queryTime = 250_400L
        val targetScroll = placements[250 * 10 + 2]
        val centerX = targetScroll.xAt(queryTime) + 90f
        val centerY = targetScroll.laneY + 22f

        val hits = index.hitTest(centerX / 1920f, centerY / 1080f, queryTime)
        assertEquals(2, hits.size)
        // Fixed item should be ordered ahead of scroll item
        assertEquals(99_999L, hits[0].danmakuId)
        assertEquals(targetScroll.item.danmakuId, hits[1].danmakuId)
    }
}
