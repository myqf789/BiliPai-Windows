package com.android.purebilibili.danmaku.engine

import com.android.purebilibili.danmaku.parser.DanmakuParser
import com.android.purebilibili.danmaku.parser.DanmakuProto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DanmakuXmlAndProtoParsingDesktopTest {

    @Test
    fun `parse xml standard top bottom reverse mode7 and mode9 bas danmakus`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <i>
              <chatserver>chat.bilibili.com</chatserver>
              <d p="1.500,1,25,16777215,1700000000,0,abc123,101">普通滚动 &amp; 实体</d>
              <d p="2.000,4,18,16711680,1700000001,0,def456,102">底部弹幕</d>
              <d p="3.000,5,36,65280,1700000002,0,ghi789,103">顶部大号</d>
              <d p="4.000,6,25,255,1700000003,0,jkl000,104">逆向滚动</d>
              <d p="5.000,7,25,16776960,1700000004,0,mno111,105">[0.25,0.5,"1-0.2",3,"高级弹幕",15,0]</d>
              <d p="6.000,9,25,16777215,1700000005,0,pqr222,106">def text t { content = "BAS文本" duration = 2s }</d>
            </i>
        """.trimIndent().encodeToByteArray()

        val parsed = DanmakuParser.parse(xml)

        assertEquals(4, parsed.standardList.size)
        val scroll = parsed.standardList[0]
        assertEquals(1500L, scroll.showAtTime)
        assertEquals(DANMAKU_LAYER_SCROLL, scroll.layerType)
        assertEquals("普通滚动 & 实体", scroll.text)
        assertEquals(101L, scroll.danmakuId)
        assertEquals("abc123", scroll.userHash)
        assertEquals(1.0f, scroll.textSizeScale)

        val bottom = parsed.standardList[1]
        assertEquals(DANMAKU_LAYER_BOTTOM, bottom.layerType)
        assertEquals(18f / 25f, bottom.textSizeScale, 0.001f)
        assertEquals(0xFFFF0000.toInt(), bottom.textColor)

        val top = parsed.standardList[2]
        assertEquals(DANMAKU_LAYER_TOP, top.layerType)
        assertEquals(36f / 25f, top.textSizeScale, 0.001f)

        val reverse = parsed.standardList[3]
        assertEquals(DANMAKU_LAYER_REVERSE, reverse.layerType)

        assertEquals(1, parsed.advancedList.size)
        val adv = parsed.advancedList.single()
        assertEquals("高级弹幕", adv.content)
        assertEquals(5000L, adv.startTimeMs)
        assertEquals(0.25f, adv.startX)
        assertEquals(0.5f, adv.startY)
        assertEquals(1.0f, adv.alphaStart)
        assertEquals(0.2f, adv.alphaEnd)

        assertEquals(1, parsed.basList.size)
        assertEquals("BAS文本", parsed.basList.single().content)
        assertEquals(2000L, parsed.basList.single().durationMs)
    }

    @Test
    fun `parse xml handles empty or malformed payload gracefully`() {
        val emptyParsed = DanmakuParser.parse(ByteArray(0))
        assertTrue(emptyParsed.standardList.isEmpty())
        assertTrue(emptyParsed.advancedList.isEmpty())
        assertTrue(emptyParsed.basList.isEmpty())

        val partialXml = """<i><d p="1.0,1,25,16777215,0,0,u1,1">有效</d><broken""".encodeToByteArray()
        val partialParsed = DanmakuParser.parse(partialXml)
        assertEquals(listOf("有效"), partialParsed.standardList.map { it.text })
    }

    @Test
    fun `parse protobuf segments preserves duplicate count and metadata`() {
        val elemBytes = buildList<Byte> {
            addVarintField(1, 9001L)
            addVarintField(2, 12_345L)
            addVarintField(3, 5L) // top
            addVarintField(4, 36L)
            addVarintField(5, 0x00FF88L)
            addBytesField(6, "uphash".encodeToByteArray())
            addBytesField(7, "前排".encodeToByteArray())
            addVarintField(9, 9L)
            addVarintField(24, DanmakuProto.DmColorfulTypeVipGradualColor.toLong())
            addVarintField(28, 4L) // duplicate count
            addVarintField(29, 1L) // isSelf
        }.toByteArray()
        val seg = buildList<Byte> {
            addBytesField(1, elemBytes)
        }.toByteArray()

        val parsed = DanmakuParser.parseProtobuf(listOf(seg))
        val item = assertNotNull(parsed.standardList.singleOrNull())
        assertEquals(9001L, item.danmakuId)
        assertEquals(12_345L, item.showAtTime)
        assertEquals(DANMAKU_LAYER_TOP, item.layerType)
        assertEquals("前排 x4", item.text)
        assertEquals(4, item.duplicateCount)
        assertTrue(item.isVipGradualColor)
        assertTrue(item.isSelf)
    }

    private fun MutableList<Byte>.addVarintField(field: Int, value: Long) {
        addVarint((field shl 3).toLong())
        addVarint(value)
    }

    private fun MutableList<Byte>.addBytesField(field: Int, bytes: ByteArray) {
        addVarint(((field shl 3) or 2).toLong())
        addVarint(bytes.size.toLong())
        bytes.forEach(::add)
    }

    private fun MutableList<Byte>.addVarint(value: Long) {
        var remaining = value
        do {
            var next = (remaining and 0x7F).toInt()
            remaining = remaining ushr 7
            if (remaining != 0L) next = next or 0x80
            add(next.toByte())
        } while (remaining != 0L)
    }
}
