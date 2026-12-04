package com.android.purebilibili.feature.video.note

import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.feature.video.player.SharedPlaybackEngineCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VideoNoteCodecDesktopTest {

    @Test
    fun `VideoNoteContentCodec roundtrips formatting quote and timestamp and jumps BiliPlayerEngine`() {
        val doc = VideoNoteEditorDocument(
            title = "Win10 迁移笔记",
            blocks = listOf(
                VideoNoteBlock.Text("重点内容：", bold = true, highlight = true),
                VideoNoteBlock.Quote("libmpv 零拷贝渲染"),
                VideoNoteBlock.Timestamp(seconds = 95L, cid = 5566L, index = 1, cidCount = 1),
            ),
        )
        val encoded = VideoNoteContentCodec.encode(doc)
        assertTrue(encoded.tags.isNotBlank())
        assertTrue(encoded.summary.contains("重点内容"))

        val decoded = VideoNoteContentCodec.decode(doc.title, encoded.content)
        assertEquals(doc.title, decoded.title)
        assertEquals(3, decoded.blocks.size)
        val boldBlock = decoded.blocks[0] as VideoNoteBlock.Text
        assertTrue(boldBlock.bold)
        assertTrue(boldBlock.highlight)
        val quoteBlock = decoded.blocks[1] as VideoNoteBlock.Quote
        assertEquals("libmpv 零拷贝渲染", quoteBlock.text)
        val tsBlock = decoded.blocks[2] as VideoNoteBlock.Timestamp
        assertEquals(95L, tsBlock.seconds)
        assertEquals("01:35", tsBlock.label)

        val seekCalls = mutableListOf<Long>()
        val fakeEngine = object : BiliPlayerEngine {
            private val _state = MutableStateFlow(PlayerEngineState())
            override val state: StateFlow<PlayerEngineState> = _state.asStateFlow()
            override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) = Unit
            override fun play() = Unit
            override fun pause() = Unit
            override fun seekTo(positionMs: Long) { seekCalls += positionMs }
            override fun setSpeed(speed: Float) = Unit
            override fun setVolume(volume: Float) = Unit
            override fun setMute(muted: Boolean) = Unit
            override fun setVideoEnabled(enabled: Boolean) = Unit
            override fun setAnime4KShaders(paths: List<String>) = Unit
            override fun addExternalSubtitle(path: String) = Unit
            override fun setExternalSubtitleVisible(visible: Boolean) = Unit
            override fun setDanmakuAssTrack(path: String) = Unit
            override fun reloadDanmakuAssTrack() = Unit
            override fun attachWindowHandle(hwnd: Long) = Unit
            override fun close() = Unit
        }
        val coordinator = SharedPlaybackEngineCoordinator(fakeEngine)
        coordinator.seekToNoteTimestamp(tsBlock.seconds)
        assertEquals(listOf(95_000L), seekCalls)
    }
}
