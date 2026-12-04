package com.android.purebilibili.feature.video.subtitle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SubtitleDocumentCodecDesktopTest {

    @Test
    fun `parses and roundtrips SRT WebVTT ASS and JSON subtitles without Media3`() {
        val srt = """
            1
            00:00:01,500 --> 00:00:03,250
            <i>Hello</i> BiliPai

            2
            00:00:04,000 --> 00:00:06,000
            第二行
        """.trimIndent()
        val srtCues = parseSubtitleDocument("sample.srt", srt)
        assertEquals(2, srtCues.size)
        assertEquals(1500L, srtCues[0].startMs)
        assertEquals(3250L, srtCues[0].endMs)
        assertEquals("Hello BiliPai", srtCues[0].content)

        val vttEncoded = encodeSubtitleDocument(srtCues, SubtitleDocumentFormat.WEBVTT)
        assertTrue(vttEncoded.startsWith("WEBVTT"))
        val vttReparsed = parseSubtitleDocument("sample.vtt", vttEncoded)
        assertEquals(srtCues, vttReparsed)

        val ass = """
            [Script Info]
            Title: Test
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:02.10,0:00:05.55,Default,,0,0,0,,{\pos(320,240)}你好\N世界
        """.trimIndent()
        val assCues = parseSubtitleDocument("track.ass", ass)
        assertEquals(1, assCues.size)
        assertEquals(2100L, assCues[0].startMs)
        assertEquals(5550L, assCues[0].endMs)
        assertEquals("你好\n世界", assCues[0].content)

        val bccJson = encodeSubtitleDocument(assCues, SubtitleDocumentFormat.JSON)
        val jsonReparsed = parseSubtitleDocument("track.bcc", bccJson)
        assertEquals(1, jsonReparsed.size)
        assertEquals("你好\n世界", jsonReparsed[0].content)
    }

    @Test
    fun `decodes UTF-16LE BOM and validates offset and identity checks`() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\n中文字幕\n"
        val bom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        val utf16Bytes = bom + text.toByteArray(Charsets.UTF_16LE)
        val decoded = decodeSubtitleDocument(utf16Bytes)
        val cues = parseSubtitleDocument("utf16.srt", decoded)
        assertEquals("中文字幕", cues.single().content)

        assertEquals(3500L, subtitlePositionForOffset(positionMs = 4000L, offsetMs = 500L))
        val id = SubtitleDocumentIdentity("BV1test", 1001L)
        assertTrue(subtitleDocumentResultBelongsTo(id, id))
        assertFalse(subtitleDocumentResultBelongsTo(SubtitleDocumentIdentity("", 1001L), id))
        assertThrows(IllegalArgumentException::class.java) {
            parseSubtitleDocument("empty.srt", "not a subtitle")
        }
    }
}
