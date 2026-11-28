package com.android.purebilibili.danmaku.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AssDanmakuGeneratorTest {

    @Test
    fun `generates valid ASS sections styles and geometry tags for all danmaku layers`() {
        val items = listOf(
            item(id = 1L, text = "Scroll {Hello}\\World", timeMs = 1_000L, layer = DANMAKU_LAYER_SCROLL, color = 0xFF1122),
            item(id = 2L, text = "TopCenter", timeMs = 1_500L, layer = DANMAKU_LAYER_TOP, color = 0x00FF00),
            item(id = 3L, text = "BottomCenter", timeMs = 2_000L, layer = DANMAKU_LAYER_BOTTOM, color = 0x0000FF),
            item(id = 4L, text = "ReverseScroll", timeMs = 2_500L, layer = DANMAKU_LAYER_REVERSE, color = 0xFFFFFF),
        )
        val config = DanmakuStyleConfig(
            resolutionWidth = 1920,
            resolutionHeight = 1080,
            fontScale = 1.0f,
            opacity = 0.5f,
            scrollDurationMs = 7_000L,
            pinnedDurationMs = 4_000L,
            displayAreaRatio = 0.5f,
            strokeWidth = 2.5f,
        )

        val doc = AssDanmakuGenerator.generate(items, config, title = "Test Video")

        assertTrue(doc.assContent.contains("[Script Info]"))
        assertTrue(doc.assContent.contains("PlayResX: 1920"))
        assertTrue(doc.assContent.contains("PlayResY: 1080"))
        assertTrue(doc.assContent.contains("WrapStyle: 2"))
        assertTrue(doc.assContent.contains("[V4+ Styles]"))
        assertTrue(doc.assContent.contains("[Events]"))
        assertEquals(4, doc.renderedCount)
        assertEquals(0, doc.filteredCount)

        // opacity=0.5 -> ASS alpha ~ 0x80
        assertTrue(doc.assContent.contains("\\alpha&H80&"))
        // RGB 0xFF1122 -> BGR 2211FF
        assertTrue(doc.assContent.contains("\\c&H2211FF&"))
        // Escaped braces and backslash
        assertTrue(doc.assContent.contains("Scroll \\{Hello\\}\\\\World"))

        val lines = doc.assContent.lineSequence().filter { it.startsWith("Dialogue:") }.toList()
        assertEquals(4, lines.size)
        assertTrue(lines[0].contains("\\an7\\move(1920,"))
        assertTrue(lines[1].contains("\\an8\\pos(960,"))
        assertTrue(lines[2].contains("\\an2\\pos(960,"))
        assertTrue(lines[3].contains("\\an7\\move(-"))
    }

    @Test
    fun `anti-overlap lane allocation separates simultaneous items and prevents faster catch-up`() {
        // Two simultaneous scroll items at t=0 must land on different lanes
        val simultaneous = listOf(
            item(id = 1L, text = "第一条弹幕", timeMs = 0L, layer = DANMAKU_LAYER_SCROLL),
            item(id = 2L, text = "第二条弹幕", timeMs = 0L, layer = DANMAKU_LAYER_SCROLL),
            item(id = 3L, text = "第一条顶部", timeMs = 0L, layer = DANMAKU_LAYER_TOP),
            item(id = 4L, text = "第二条顶部", timeMs = 500L, layer = DANMAKU_LAYER_TOP),
        )
        val config = DanmakuStyleConfig(
            resolutionWidth = 1920,
            resolutionHeight = 1080,
            displayAreaRatio = 0.5f,
            scrollDurationMs = 7_000L,
            pinnedDurationMs = 4_000L,
        )
        val doc = AssDanmakuGenerator.generate(simultaneous, config)
        val scrollPlacements = doc.placements.filter { it.isScroll }
        assertEquals(2, scrollPlacements.size)
        assertTrue(scrollPlacements[0].laneY != scrollPlacements[1].laneY, "Simultaneous scroll items must use distinct lanes")

        val topPlacements = doc.placements.filter { !it.isScroll }
        assertEquals(2, topPlacements.size)
        assertTrue(topPlacements[0].laneY != topPlacements[1].laneY, "Overlapping top items must use distinct lanes")

        // Catch-up check: short item at t=0, very long (faster) item at t=1500ms would overtake before exiting
        val shortFirst = item(id = 10L, text = "短", timeMs = 0L, layer = DANMAKU_LAYER_SCROLL)
        val longFaster = item(id = 11L, text = "这是一条非常非常非常非常非常非常长的弹幕肯定跑得更快", timeMs = 1_500L, layer = DANMAKU_LAYER_SCROLL)
        val catchUpDoc = AssDanmakuGenerator.generate(listOf(shortFirst, longFaster), config)
        val p0 = catchUpDoc.placements[0]
        val p1 = catchUpDoc.placements[1]
        assertTrue(p0.laneY != p1.laneY, "Faster incoming scroll item must be moved to another lane to avoid mid-screen catch-up")
    }

    @Test
    fun `filters blockTypes keywords regex userHashes hiddenIds and appends UP badge`() {
        val items = listOf(
            item(id = 1L, text = "普通允许弹幕", timeMs = 100L, layer = DANMAKU_LAYER_SCROLL, userHash = "owner123"),
            item(id = 2L, text = "被屏蔽顶部", timeMs = 200L, layer = DANMAKU_LAYER_TOP, userHash = "u2"),
            item(id = 3L, text = "彩色弹幕", timeMs = 300L, layer = DANMAKU_LAYER_SCROLL, color = 0xFF00AA, userHash = "u3"),
            item(id = 4L, text = "包含广告关键词", timeMs = 400L, layer = DANMAKU_LAYER_SCROLL, userHash = "u4"),
            item(id = 5L, text = "剧透12345", timeMs = 500L, layer = DANMAKU_LAYER_SCROLL, userHash = "u5"),
            item(id = 6L, text = "黑名单用户", timeMs = 600L, layer = DANMAKU_LAYER_SCROLL, userHash = "badHash99"),
            item(id = 7L, text = "临时隐藏 x3", mergedOriginalText = "临时隐藏", timeMs = 700L, layer = DANMAKU_LAYER_SCROLL),
            item(id = 8L, text = "按ID隐藏", timeMs = 800L, layer = DANMAKU_LAYER_SCROLL),
        )
        val config = DanmakuStyleConfig(
            blockTypes = DanmakuBlockTypes(
                allowScroll = true,
                allowTop = false,
                allowBottom = true,
                allowColorful = false,
            ),
            blockedKeywords = listOf("广告", "regex:剧透\\d+"),
            blockedUserHashes = setOf("uid:badHash99"),
            hiddenIds = setOf(8L),
            hiddenTexts = setOf("临时隐藏"),
            upOwnerUserHash = "owner123",
            upBadgePrefix = "[UP] ",
        )

        val doc = AssDanmakuGenerator.generate(items, config)

        assertEquals(1, doc.renderedCount)
        assertEquals(7, doc.filteredCount)
        assertEquals(1L, doc.placements.single().item.danmakuId)
        assertTrue(doc.assContent.contains("[UP] "))
        assertTrue(doc.assContent.contains("普通允许弹幕"))
        assertFalse(doc.assContent.contains("被屏蔽顶部"))
        assertFalse(doc.assContent.contains("彩色弹幕"))
        assertFalse(doc.assContent.contains("广告"))
        assertFalse(doc.assContent.contains("剧透"))
        assertFalse(doc.assContent.contains("黑名单用户"))
        assertFalse(doc.assContent.contains("临时隐藏"))
        assertFalse(doc.assContent.contains("按ID隐藏"))
    }

    @Test
    fun `displayAreaRatio restricts maximum vertical lanes`() {
        val items = (1..20).map { i ->
            item(id = i.toLong(), text = "弹幕$i", timeMs = 0L, layer = DANMAKU_LAYER_SCROLL)
        }
        val quarterArea = DanmakuStyleConfig(
            resolutionWidth = 1920,
            resolutionHeight = 1080,
            displayAreaRatio = 0.25f,
            baseFontSizePx = 44f,
            lineHeightMultiplier = 1.35f,
        )
        val doc = AssDanmakuGenerator.generate(items, quarterArea)
        val maxBottom = doc.placements.maxOf { it.laneY + it.heightPx }
        // 25% of 1080 = 270px; all lanes must stay inside top quarter band
        assertTrue(maxBottom <= 290f, "Expected lanes within top 25% area, got maxBottom=$maxBottom")
    }

    private fun item(
        id: Long,
        text: String,
        timeMs: Long,
        layer: Int,
        color: Int = 0xFFFFFF,
        userHash: String = "",
        mergedOriginalText: String? = null,
    ) = DanmakuItem().apply {
        danmakuId = id
        this.text = text
        this.mergedOriginalText = mergedOriginalText
        showAtTime = timeMs
        layerType = layer
        textColor = color
        this.userHash = userHash
    }
}
