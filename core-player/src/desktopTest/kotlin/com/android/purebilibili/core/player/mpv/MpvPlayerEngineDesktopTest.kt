package com.android.purebilibili.core.player.mpv

import com.android.purebilibili.core.player.Anime4KController
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.PlayerEngineAnime4KController
import com.android.purebilibili.core.player.PlayerEngineStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class MpvPlayerEngineDesktopTest {

    @Test
    fun `default init options enforce Win10 d3d11va and memory bounds`() {
        val options = MpvPlayerOptions.defaultInitOptions(headless = false, windowHandle = 0x1234L)
        assertEquals("gpu", options["vo"])
        assertEquals("d3d11", options["gpu-api"])
        assertEquals("d3d11va,dxva2", options["hwdec"])
        assertEquals("32MiB", options["demuxer-max-bytes"])
        assertEquals("16MiB", options["demuxer-max-back-bytes"])
        assertEquals("yes", options["keep-open"])
        assertEquals("yes", options["idle"])
        assertEquals("4660", options["wid"])

        val headerFields = MpvPlayerOptions.formatHttpHeaderFields(
            mapOf(
                "User-Agent" to "CustomUA/1.0",
                "Origin" to "https://www.bilibili.com",
            )
        )
        assertTrue(headerFields.contains("Referer: https://www.bilibili.com/"))
        assertTrue(headerFields.contains("Origin: https://www.bilibili.com"))
        assertFalse(headerFields.contains("User-Agent"))
        assertEquals(
            "CustomUA/1.0",
            MpvPlayerOptions.extractUserAgent(mapOf("user-agent" to "CustomUA/1.0")),
        )

        val edl = MpvPlayerOptions.buildEdlUri(
            listOf(
                "https://cdn.example.com/seg1.flv?a=1&b=2",
                "https://cdn.example.com/seg2.flv?c=3;4",
            )
        )
        assertTrue(edl.startsWith("edl://%"))
        assertTrue(edl.contains("seg1.flv?a=1&b=2"))
        assertTrue(edl.contains("seg2.flv?c=3;4"))
    }

    @Test
    fun `real libmpv engine initializes headless, toggles vid-vo, switches Anime4K shaders, and closes cleanly`() {
        val nativeDir = LibMpvLoader.resolveNativeDir()
        assertTrue(Files.isRegularFile(nativeDir.resolve("libmpv-2.dll")))

        MpvPlayerEngine(headless = true).use { engine ->
            assertTrue(engine.clientApiVersion() > 0L)
            assertEquals(PlayerEngineStatus.IDLE, engine.state.value.status)

            // Verify listen-only mode sets vid=no and vo=null, and restoring re-enables vid=auto.
            engine.setVideoEnabled(false)
            assertFalse(engine.state.value.videoEnabled)
            assertEquals("no", engine.getPropertyString("vid"))
            assertEquals("null", engine.getPropertyString("vo"))

            engine.setVideoEnabled(true)
            assertTrue(engine.state.value.videoEnabled)
            assertEquals("auto", engine.getPropertyString("vid"))

            // Verify Anime4K glsl-shaders hot-switching and clearing.
            val anime4k: Anime4KController = PlayerEngineAnime4KController(engine)
            val shaderPaths = listOf(
                "E:/Bilipai/app/src/main/assets/anime4k/Anime4K_Clamp_Highlights.glsl",
                "E:/Bilipai/app/src/main/assets/anime4k/Anime4K_Restore_CNN_S.glsl",
            )
            anime4k.applyShaders(shaderPaths)
            assertEquals(shaderPaths, engine.state.value.activeAnime4KShaders)
            val glslProp = engine.getPropertyString("glsl-shaders").orEmpty()
            assertTrue(glslProp.contains("Anime4K_Clamp_Highlights.glsl"))
            assertTrue(glslProp.contains("Anime4K_Restore_CNN_S.glsl"))
            assertTrue(glslProp.contains(File.pathSeparator) || shaderPaths.size == 1)

            anime4k.clear()
            assertTrue(engine.state.value.activeAnime4KShaders.isEmpty())
            assertEquals("", engine.getPropertyString("glsl-shaders").orEmpty())

            anime4k.applyPreset(Anime4KPresetMode.EFFICIENCY, "E:/Bilipai/app/src/main/assets/anime4k")
            assertEquals(7, anime4k.activeShaderPaths.size)
            assertEquals(Anime4KPresetMode.EFFICIENCY, anime4k.activeMode)
            anime4k.clear()
            assertEquals("", engine.getPropertyString("glsl-shaders").orEmpty())

            // Verify speed, volume, mute, subtitle visibility & window handle properties.
            engine.setSpeed(1.5f)
            engine.setVolume(0.75f)
            engine.setMute(true)
            engine.setExternalSubtitleVisible(false)
            engine.attachWindowHandle(0L)

            assertEquals(1.5f, engine.state.value.speed)
            assertEquals(0.75f, engine.state.value.volume)
            assertTrue(engine.state.value.muted)
            assertFalse(engine.state.value.externalSubtitleVisible)
            assertEquals("no", engine.getPropertyString("sub-visibility"))
            assertEquals("yes", engine.getPropertyString("mute"))
        }
    }
}
