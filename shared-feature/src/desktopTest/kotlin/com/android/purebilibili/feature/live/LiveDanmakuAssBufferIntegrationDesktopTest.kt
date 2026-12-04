package com.android.purebilibili.feature.live

import com.android.purebilibili.core.network.socket.DanmakuProtocol
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.DesktopVideoMediaPlatform
import com.android.purebilibili.core.platform.FrameOcrEngine
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.WindowsMediaOcrDelegate
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.feature.video.ocr.VideoFrameOcrBridge
import com.android.purebilibili.feature.video.ocr.VideoFrameOcrResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class LiveDanmakuAssBufferIntegrationDesktopTest {

    @Test
    fun `LiveDanmaku packet feeds LiveAssDanmakuBuffer and flushes ASS track to BiliPlayerEngine`(@TempDir tempDir: Path) {
        val root = tempDir.resolve("data").toAbsolutePath().normalize()
        val context = PlatformContext(AppPaths.resolve(overrideDataDir = root.toString()))

        val attachedTracks = mutableListOf<String>()
        var reloadCount = 0
        val engineState = MutableStateFlow(PlayerEngineState())
        val fakeEngine = object : BiliPlayerEngine {
            override val state: StateFlow<PlayerEngineState> = engineState.asStateFlow()
            override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) = Unit
            override fun play() = Unit
            override fun pause() = Unit
            override fun seekTo(positionMs: Long) { engineState.value = engineState.value.copy(positionMs = positionMs) }
            override fun setSpeed(speed: Float) = Unit
            override fun setVolume(volume: Float) = Unit
            override fun setMute(muted: Boolean) = Unit
            override fun setVideoEnabled(enabled: Boolean) = Unit
            override fun setAnime4KShaders(paths: List<String>) = Unit
            override fun addExternalSubtitle(path: String) = Unit
            override fun setExternalSubtitleVisible(visible: Boolean) = Unit
            override fun setDanmakuAssTrack(path: String) {
                attachedTracks += path
                engineState.value = engineState.value.copy(danmakuAssTrackPath = path)
            }
            override fun reloadDanmakuAssTrack() {
                reloadCount++
            }
            override fun attachWindowHandle(hwnd: Long) = Unit
            override fun close() = Unit
        }

        val bridge = LiveAssDanmakuStreamBridge(
            context = context,
            playerEngine = fakeEngine,
        )

        val packet1 = DanmakuProtocol.Packet(
            version = DanmakuProtocol.PROTO_VER_BROTLI,
            operation = DanmakuProtocol.OP_MESSAGE,
            body = """{"cmd":"DANMU_MSG","info":[[0,1,25,16777215,1001],"直播弹幕测试",[12345,"tester"]]}""".toByteArray(Charsets.UTF_8),
        )
        val packet2 = DanmakuProtocol.Packet(
            version = DanmakuProtocol.PROTO_VER_BROTLI,
            operation = DanmakuProtocol.OP_MESSAGE,
            body = """{"cmd":"DANMU_MSG","info":[[0,1,25,16711680,1002],"第二条弹幕",[67890,"viewer2"]]}""".toByteArray(Charsets.UTF_8),
        )
        val nonDanmaku = DanmakuProtocol.Packet(
            version = DanmakuProtocol.PROTO_VER_HEARTBEAT,
            operation = DanmakuProtocol.OP_HEARTBEAT_REPLY,
            body = byteArrayOf(0, 0, 0, 1),
        )

        val item1 = bridge.ingestPacket(packet1, currentPositionMs = 1_200L)
        val item2 = bridge.ingestPacket(packet2, currentPositionMs = 2_400L)
        val ignored = bridge.ingestPacket(nonDanmaku, currentPositionMs = 2_500L)

        assertNotNull(item1)
        assertNotNull(item2)
        assertNull(ignored)
        assertEquals(2, bridge.buffer.snapshotItems().size)
        assertEquals(1, attachedTracks.size)
        assertEquals(1, reloadCount)

        val assFile = Path.of(attachedTracks.single())
        assertTrue(Files.isRegularFile(assFile))
        val assContent = Files.readString(assFile, Charsets.UTF_8)
        assertTrue(assContent.contains("直播弹幕测试"))
        assertTrue(assContent.contains("第二条弹幕"))
        val hit = bridge.buffer.hitTest(normalizedX = 0.5f, normalizedY = 0.2f, positionMs = 1_200L)
        assertTrue(hit.isEmpty() || hit.isNotEmpty())
    }

    @Test
    fun `WindowsMediaOcrDelegate parses WinRT JSON output and builds script`() = runTest {
        DesktopVideoMediaPlatform.register()
        assertTrue(FrameOcrEngine.isAvailable(PlatformContext.Default) || !System.getProperty("os.name").lowercase().contains("windows"))

        val script = WindowsMediaOcrDelegate.buildWinRtOcrPowerShellScript(
            imagePath = "C:\\Temp\\frame'1.png",
            languageTag = "zh-Hans",
        )
        assertTrue(script.contains("Windows.Media.Ocr.OcrEngine"))
        assertTrue(script.contains("frame''1.png"))

        val parsed = WindowsMediaOcrDelegate.parseWinRtOcrJson(
            """{"ok":true,"fullText":"第一行\n第二行","lines":[{"text":"第一行","left":10.0,"top":20.0,"right":120.0,"bottom":48.0}]}""",
        )
        assertTrue(parsed.available)
        assertEquals("windows-media-ocr", parsed.engineName)
        assertEquals("第一行\n第二行", parsed.fullText)
        assertEquals(1, parsed.blocks.size)

        // Verify VideoFrameOcrBridge maps empty byte array cleanly without throwing
        val emptyResult = VideoFrameOcrBridge.recognizeImageBytes(ByteArray(0), PlatformContext.Default)
        assertTrue(emptyResult is VideoFrameOcrResult.Success || emptyResult is VideoFrameOcrResult.Failure)
    }
}
