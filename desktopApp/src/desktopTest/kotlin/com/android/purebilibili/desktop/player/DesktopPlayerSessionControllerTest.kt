package com.android.purebilibili.desktop.player

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerDecoderBackend
import com.android.purebilibili.core.player.PlayerDecoderStats
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_SCROLL
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_TOP
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.FormatItem
import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.feature.plugin.Anime4KPlugin
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths

class DesktopPlayerSessionControllerTest {

    private class FakeBiliPlayerEngine : BiliPlayerEngine {
        private val mutableState = MutableStateFlow(
            PlayerEngineState(
                status = PlayerEngineStatus.READY,
                durationMs = 120_000L,
                videoEnabled = true,
                decoderStats = PlayerDecoderStats(
                    backend = PlayerDecoderBackend.HARDWARE,
                    hwdecCurrent = "d3d11va",
                    videoOutputDriver = "gpu",
                    width = 1920,
                    height = 1080,
                ),
            )
        )
        override val state: StateFlow<PlayerEngineState> = mutableState.asStateFlow()

        var reloadDanmakuCalls = 0
        var loadCalls = 0
        var lastLoadedSource: PlaybackMediaSource? = null
        var hwDecodeEnabled: Boolean? = null
        var hwDecodeCalls = 0

        override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) {
            loadCalls++
            lastLoadedSource = source
            mutableState.update {
                it.copy(
                    status = PlayerEngineStatus.READY,
                    playing = playWhenReady,
                    positionMs = source.startPositionMs,
                )
            }
        }

        override fun play() {
            mutableState.update { it.copy(playing = true) }
        }

        override fun pause() {
            mutableState.update { it.copy(playing = false) }
        }

        override fun seekTo(positionMs: Long) {
            mutableState.update { it.copy(positionMs = positionMs) }
        }

        override fun setSpeed(speed: Float) {
            mutableState.update { it.copy(speed = speed) }
        }

        override fun setVolume(volume: Float) {
            mutableState.update { it.copy(volume = volume) }
        }

        override fun setMute(muted: Boolean) {
            mutableState.update { it.copy(muted = muted) }
        }

        override fun setVideoEnabled(enabled: Boolean) {
            mutableState.update {
                it.copy(
                    videoEnabled = enabled,
                    decoderStats = it.decoderStats.copy(
                        videoOutputDriver = if (enabled) "gpu" else "null",
                        backend = if (enabled) PlayerDecoderBackend.HARDWARE else PlayerDecoderBackend.DISABLED,
                    ),
                )
            }
        }

        override fun setHardwareDecodeEnabled(enabled: Boolean) {
            hwDecodeEnabled = enabled
            hwDecodeCalls++
            mutableState.update {
                it.copy(
                    decoderStats = it.decoderStats.copy(
                        hwdecCurrent = if (enabled) "d3d11va" else "no",
                        backend = when {
                            !it.videoEnabled -> PlayerDecoderBackend.DISABLED
                            enabled -> PlayerDecoderBackend.HARDWARE
                            else -> PlayerDecoderBackend.SOFTWARE
                        },
                    ),
                )
            }
        }

        override fun setAnime4KShaders(paths: List<String>) {
            mutableState.update { it.copy(activeAnime4KShaders = paths) }
        }

        override fun addExternalSubtitle(path: String) {
            mutableState.update { it.copy(externalSubtitlePath = path, externalSubtitleVisible = true) }
        }

        override fun setExternalSubtitleVisible(visible: Boolean) {
            mutableState.update { it.copy(externalSubtitleVisible = visible) }
        }

        override fun setDanmakuAssTrack(path: String) {
            mutableState.update { it.copy(danmakuAssTrackPath = path) }
        }

        override fun reloadDanmakuAssTrack() {
            reloadDanmakuCalls++
        }

        override fun attachWindowHandle(hwnd: Long) {
            mutableState.update { it.copy(attachedWindowHandle = hwnd) }
        }

        override fun close() {
            mutableState.update { it.copy(status = PlayerEngineStatus.RELEASED) }
        }
    }

    @Test
    fun `anime4k presets resolve shaders from assets and clear cleanly when OFF`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-anime4k-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            DesktopPlayerSessionController(engine = engine, storageConfig = storage).use { controller ->
                assertEquals(Anime4KPresetMode.OFF, controller.uiState.value.anime4KPreset)
                assertTrue(engine.state.value.activeAnime4KShaders.isEmpty())

                controller.setAnime4KPreset(Anime4KPresetMode.EFFICIENCY)
                assertEquals(Anime4KPresetMode.EFFICIENCY, controller.uiState.value.anime4KPreset)
                assertEquals(7, engine.state.value.activeAnime4KShaders.size)
                assertTrue(engine.state.value.activeAnime4KShaders.all { Files.isRegularFile(Paths.get(it)) })

                controller.setAnime4KPreset(Anime4KPresetMode.QUALITY)
                assertEquals(Anime4KPresetMode.QUALITY, controller.uiState.value.anime4KPreset)
                assertEquals(6, engine.state.value.activeAnime4KShaders.size)
                assertTrue(engine.state.value.activeAnime4KShaders.all { Files.isRegularFile(Paths.get(it)) })

                controller.setAnime4KPreset(Anime4KPresetMode.OFF)
                assertEquals(Anime4KPresetMode.OFF, controller.uiState.value.anime4KPreset)
                assertTrue(engine.state.value.activeAnime4KShaders.isEmpty())
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `subtitle codec parses and roundtrips SRT VTT ASS BCC and JSON`() {
        val text = "字幕测试"
        assertEquals(text, decodeSubtitleDocument("\uFEFF$text".toByteArray(Charsets.UTF_8)))
        assertEquals(text, decodeSubtitleDocument("\uFEFF$text".toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, decodeSubtitleDocument("\uFEFF$text".toByteArray(Charsets.UTF_16BE)))

        val srt = "2\r\n00:00:02,000 --> 00:00:03,250\r\nsecond\r\n\r\n1\r\n00:00:00,500 --> 00:00:01,500\r\nhello\r\nworld\r\n"
        val srtCues = DesktopSubtitleCodec.parse("sample.srt", srt)
        assertEquals(listOf(500L, 2000L), srtCues.map { it.startMs })
        assertEquals("hello\nworld", srtCues.first().content)

        val vtt = "\uFEFFWEBVTT\n\nNOTE skip\n00:00.000 --> 00:01.000\nskip me\n\ncue-1\n00:01.250 --> 00:02.750 align:center\n<ruby>汉<rt>han</rt></ruby> &amp; <i>ok</i>\n"
        val vttCues = DesktopSubtitleCodec.parse("sample.vtt", vtt)
        assertEquals(1, vttCues.size)
        assertEquals("汉 & ok", vttCues.single().content)

        val ass = """
            [Script Info]
            Title: demo
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.23,0:00:03.45,Default,,0,0,0,,{\b1}Hello, world\Nnext line
        """.trimIndent()
        val assCues = DesktopSubtitleCodec.parse("sample.ass", ass)
        assertEquals(1230L, assCues.single().startMs)
        assertEquals(3450L, assCues.single().endMs)
        assertEquals("Hello, world\nnext line", assCues.single().content)

        val roundtripInput = listOf(SubtitleCue(1250L, 3_600_120L, "你好\nsecond line"))
        SubtitleDocumentFormat.entries.forEach { format ->
            val encoded = DesktopSubtitleCodec.encode(roundtripInput, format)
            val reparsed = DesktopSubtitleCodec.parse("out.${format.extension}", encoded)
            assertEquals(roundtripInput, reparsed, "Roundtrip mismatch for $format")
        }
    }

    @Test
    fun `listen mode toggles vid-no vo-null and subtitle import attaches playable track`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-listen-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            DesktopPlayerSessionController(engine = engine, storageConfig = storage).use { controller ->
                controller.setListenMode(true)
                assertTrue(controller.uiState.value.listenMode)
                assertFalse(engine.state.value.videoEnabled)
                assertEquals("null", engine.state.value.decoderStats.videoOutputDriver)

                controller.setListenMode(false)
                assertFalse(controller.uiState.value.listenMode)
                assertTrue(engine.state.value.videoEnabled)
                assertEquals("gpu", engine.state.value.decoderStats.videoOutputDriver)

                val bcc = """{"body":[{"from":1.0,"to":2.5,"content":"双语测试"}]}""".toByteArray(StandardCharsets.UTF_8)
                val cues = controller.importExternalSubtitle("track.bcc", bcc)
                assertEquals(1, cues.size)
                val attachedPath = engine.state.value.externalSubtitlePath
                assertNotNull(attachedPath)
                assertTrue(Files.isRegularFile(Paths.get(attachedPath!!)))
                assertTrue(controller.exportExternalSubtitle(SubtitleDocumentFormat.SRT).contains("双语测试"))
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `danmaku spatial hit-test block recall like copy and toggle visibility work cleanly`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-danmaku-host-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            var copiedResult: String? = null
            var likedId: Long? = null
            var blockedHash: String? = null
            var recalledId: Long? = null

            val controller = DesktopPlayerSessionController(
                engine = engine,
                storageConfig = storage,
                hooks = DesktopPlaybackHooks(
                    onLikeDanmaku = { likedId = it.danmakuId },
                    onCopyDanmaku = { _, text -> copiedResult = text },
                    onBlockDanmaku = { blockedHash = it.userHash },
                    onRecallDanmaku = { recalledId = it.danmakuId },
                ),
            )
            controller.use {
                val item1 = DanmakuItem().apply {
                    danmakuId = 101L
                    text = "测试命中弹幕 x2"
                    mergedOriginalText = "测试命中弹幕"
                    showAtTime = 1_000L
                    layerType = DANMAKU_LAYER_SCROLL
                    userHash = "spamUser01"
                }
                val item2 = DanmakuItem().apply {
                    danmakuId = 102L
                    text = "顶部固定弹幕"
                    showAtTime = 1_000L
                    layerType = DANMAKU_LAYER_TOP
                    userHash = "goodUser02"
                }
                controller.loadDanmakuItems(listOf(item1, item2))
                assertNotNull(engine.state.value.danmakuAssTrackPath)

                val p1 = controller.danmakuEngine.currentDocument().placements.first { it.item.danmakuId == 101L }
                val hitPosMs = 2_500L
                // Project into a pillarboxed 2400x1080 canvas (16:9 video centered with 240px left/right bars)
                val videoNormX = (p1.xAt(hitPosMs) + p1.widthPx * 0.5f) / 1920f
                val videoNormY = (p1.laneY + p1.heightPx * 0.5f) / 1080f
                val canvasX = 240f + videoNormX * 1920f
                val canvasY = videoNormY * 1080f

                val hit = controller.hitTestDanmaku(
                    canvasX = canvasX,
                    canvasY = canvasY,
                    canvasWidth = 2400f,
                    canvasHeight = 1080f,
                    positionMsOverride = hitPosMs,
                )
                assertNotNull(hit)
                assertEquals(101L, hit!!.item.danmakuId)

                // Outside video area (in left pillarbox bar) must miss
                assertNull(
                    controller.hitTestDanmaku(
                        canvasX = 100f,
                        canvasY = canvasY,
                        canvasWidth = 2400f,
                        canvasHeight = 1080f,
                        positionMsOverride = hitPosMs,
                    )
                )

                // Like, Copy, Block
                controller.likeDanmaku(hit.item)
                assertEquals(101L, likedId)
                assertTrue(101L in controller.uiState.value.likedDanmakuIds)

                val copied = controller.copyDanmakuText(hit.item)
                assertEquals("测试命中弹幕", copied)
                assertEquals("测试命中弹幕", copiedResult)

                controller.blockDanmaku(hit.item)
                assertEquals("spamUser01", blockedHash)
                assertTrue("spamUser01" in controller.uiState.value.blockedUserHashes)
                assertNull(
                    controller.hitTestDanmaku(
                        canvasX = canvasX,
                        canvasY = canvasY,
                        canvasWidth = 2400f,
                        canvasHeight = 1080f,
                        positionMsOverride = hitPosMs,
                    )
                )

                // Toggle danmaku visibility OFF -> ASS cleared, external subtitles untouched
                controller.setDanmakuVisible(false)
                assertEquals(0, controller.danmakuEngine.currentDocument().renderedCount)
                assertTrue(engine.state.value.externalSubtitleVisible)

                // Toggle danmaku visibility ON -> item2 returns, then recall item2
                controller.setDanmakuVisible(true)
                assertEquals(1, controller.danmakuEngine.currentDocument().renderedCount)
                controller.recallDanmaku(item2)
                assertEquals(102L, recalledId)
                assertEquals(0, controller.danmakuEngine.currentDocument().renderedCount)
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `keyboard and mouse shortcut mapping handles seek, long-press 2x, volume, F, D, M, Esc`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-shortcuts-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            DesktopPlayerSessionController(engine = engine, storageConfig = storage).use { controller ->
                val sc = controller.shortcutController

                // Space -> Play/Pause
                assertTrue(controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.SPACE)!!))
                assertTrue(engine.state.value.playing)
                assertTrue(controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.SPACE)!!))
                assertFalse(engine.state.value.playing)

                // Right short tap -> +5000ms
                assertNull(sc.onKeyDown(DesktopShortcutKey.RIGHT, nowMs = 1_000L))
                val tapAction = sc.onKeyUp(DesktopShortcutKey.RIGHT, nowMs = 1_120L)
                assertEquals(DesktopPlayerShortcutAction.SeekRelative(5_000L), tapAction)
                controller.handleShortcutAction(tapAction!!)
                assertEquals(5_000L, engine.state.value.positionMs)

                // Left -> -5000ms
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.LEFT)!!)
                assertEquals(0L, engine.state.value.positionMs)

                // Right long-press >= 300ms -> 2.0x boost, release restores 1.0x
                assertNull(sc.onKeyDown(DesktopShortcutKey.RIGHT, nowMs = 2_000L))
                val boostStart = sc.checkLongPressTick(nowMs = 2_350L)
                assertEquals(DesktopPlayerShortcutAction.SetLongPressBoost(true), boostStart)
                controller.handleShortcutAction(boostStart!!)
                assertEquals(2.0f, engine.state.value.speed)

                val boostEnd = sc.onKeyUp(DesktopShortcutKey.RIGHT, nowMs = 2_800L)
                assertEquals(DesktopPlayerShortcutAction.SetLongPressBoost(false), boostEnd)
                controller.handleShortcutAction(boostEnd!!)
                assertEquals(1.0f, engine.state.value.speed)

                // Up/Down & Mouse Wheel -> Volume
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.UP)!!)
                assertEquals(1.05f, engine.state.value.volume, 0.001f)
                controller.handleShortcutAction(sc.onMouseWheel(wheelRotation = 2)!!)
                assertEquals(0.95f, engine.state.value.volume, 0.001f)

                // M -> Mute
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.M)!!)
                assertTrue(engine.state.value.muted)

                // D -> Danmaku toggle
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.D)!!)
                assertFalse(controller.uiState.value.danmakuVisible)

                // F -> Fullscreen, Esc -> Exit Fullscreen
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.F)!!)
                assertTrue(controller.uiState.value.isFullscreen)
                controller.handleShortcutAction(sc.onKeyDown(DesktopShortcutKey.ESCAPE)!!)
                assertFalse(controller.uiState.value.isFullscreen)
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `dash quality audio and cdn selection hooks switch streams while preserving position`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-dash-hooks-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            var lastQualitySelected: Int? = null
            var lastAudioSelected: Int? = null
            var lastCdnSelected: String? = null

            val controller = DesktopPlayerSessionController(
                engine = engine,
                storageConfig = storage,
                hooks = DesktopPlaybackHooks(
                    onQualitySelected = { lastQualitySelected = it.qualityId },
                    onAudioSelected = { lastAudioSelected = it.audioId },
                    onCdnSelected = { lastCdnSelected = it.host },
                ),
            )
            controller.use {
                val playUrlData = PlayUrlData(
                    timelength = 60_000L,
                    supportFormats = listOf(
                        FormatItem(quality = 80, newDescription = "1080P 高清"),
                        FormatItem(quality = 64, newDescription = "720P 高清"),
                    ),
                    dash = Dash(
                        duration = 60,
                        minBufferTime = 1.5f,
                        video = listOf(
                            DashVideo(
                                id = 80,
                                baseUrl = "https://upos-sz-mirrorali.bilivideo.com/v1080.m4s",
                                backupUrl = listOf("https://upos-sz-mirrorcos.bilivideo.com/v1080.m4s"),
                                bandwidth = 4_000_000,
                                codecs = "hev1.1.6.L120.90",
                            ),
                            DashVideo(
                                id = 64,
                                baseUrl = "https://upos-sz-mirrorali.bilivideo.com/v720.m4s",
                                bandwidth = 2_000_000,
                                codecs = "avc1.640028",
                            ),
                        ),
                        audio = listOf(
                            DashAudio(
                                id = 30280,
                                baseUrl = "https://upos-sz-mirrorali.bilivideo.com/a192.m4s",
                                backupUrl = listOf("https://upos-sz-mirrorcos.bilivideo.com/a192.m4s"),
                                bandwidth = 192_000,
                                codecs = "mp4a.40.2",
                            ),
                            DashAudio(
                                id = 30216,
                                baseUrl = "https://upos-sz-mirrorali.bilivideo.com/a64.m4s",
                                bandwidth = 64_000,
                                codecs = "mp4a.40.2",
                            ),
                        ),
                    ),
                )

                controller.loadPlayUrlData(
                    playUrlData = playUrlData,
                    title = "DASH Sample",
                    bvid = "BV1xx411c7mD",
                    cid = 123456L,
                )
                assertEquals(80, controller.uiState.value.selectedQualityId)
                assertEquals(30280, controller.uiState.value.selectedAudioId)
                assertEquals(2, controller.uiState.value.cdnOptions.size)
                assertEquals(1, engine.loadCalls)

                // Re-clicking already active quality/audio/CDN must be a no-op (no stream reload stall)
                controller.selectQuality(80)
                controller.selectAudioTrack(30280)
                controller.selectCdn(0)
                assertEquals(1, engine.loadCalls)

                engine.seekTo(18_500L)
                controller.selectQuality(64)
                assertEquals(2, engine.loadCalls)
                assertEquals(64, lastQualitySelected)
                assertEquals(18_500L, (engine.lastLoadedSource as PlaybackMediaSource.Dash).startPositionMs)

                controller.selectAudioTrack(30216)
                assertEquals(30216, lastAudioSelected)

                controller.selectQuality(80)
                controller.selectCdn(1)
                assertEquals("upos-sz-mirrorcos.bilivideo.com", lastCdnSelected)
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `danmaku opacity preserves zero and custom values across speed changes and split-track offline load`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-v0117-parity-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val engine = FakeBiliPlayerEngine()
            DesktopPlayerSessionController(engine = engine, storageConfig = storage).use { controller ->
                assertEquals(DANMAKU_DEFAULT_OPACITY, controller.uiState.value.danmakuStyle.opacity, 0.0001f)

                controller.setDanmakuOpacity(0f)
                assertEquals(0f, controller.uiState.value.danmakuStyle.opacity, 0.0001f)

                // Speed changes and visibility toggles must preserve custom opacity (including 0f)
                controller.setSpeed(1.5f)
                assertEquals(0f, controller.uiState.value.danmakuStyle.opacity, 0.0001f)
                assertEquals(150, controller.uiState.value.danmakuStyle.playSpeedPercent)

                controller.setDanmakuOpacity(0.42f)
                controller.setDanmakuVisible(false)
                controller.setDanmakuVisible(true)
                assertEquals(0.42f, controller.uiState.value.danmakuStyle.opacity, 0.0001f)

                // Split-track offline cache maps cleanly to Dash source with zero HTTP headers
                controller.loadOfflineSplitTracks(
                    videoFilePath = "data/downloads/BV1demo/video.mp4",
                    audioFilePath = "data/downloads/BV1demo/audio.m4a",
                    title = "Offline Split Track",
                    bvid = "BV1demo",
                    cid = 999L,
                    startPositionMs = 20_000L,
                )
                val dashSource = engine.lastLoadedSource as PlaybackMediaSource.Dash
                assertEquals("data/downloads/BV1demo/video.mp4", dashSource.videoUrl)
                assertEquals("data/downloads/BV1demo/audio.m4a", dashSource.audioUrl)
                assertTrue(dashSource.headers.isEmpty())
                assertEquals(20_000L, dashSource.startPositionMs)

                // Podcast ±15s quick seek step
                controller.seekPodcastStep(forward = true)
                assertEquals(35_000L, engine.state.value.positionMs)
                controller.seekPodcastStep(forward = false)
                assertEquals(20_000L, engine.state.value.positionMs)
            }
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `live smoke runner executes end-to-end against native libmpv-2 dll`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-smoke-test")
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val diag = DesktopPlayerSmokeRunner.run(storage)
            assertTrue(diag.mpvApiVersion > 0L)
            assertEquals(7, diag.anime4kShaderCount)
            assertEquals(2, diag.danmakuCount)
            assertEquals(2, diag.assRenderedCount)
            assertEquals(1, diag.subtitleCueCount)
            assertEquals("no", diag.listenModeVid)
            assertEquals("null", diag.listenModeVo)
            assertTrue(diag.restoredVid == "auto" || diag.restoredVid == "1")
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `setHardwareDecodeEnabled toggles mpv hwdec property and engine decoder backend`() {
        val fakeEngine = FakeBiliPlayerEngine()
        fakeEngine.setHardwareDecodeEnabled(false)
        assertEquals(false, fakeEngine.hwDecodeEnabled)
        assertEquals("no", fakeEngine.state.value.decoderStats.hwdecCurrent)
        assertEquals(PlayerDecoderBackend.SOFTWARE, fakeEngine.state.value.decoderStats.backend)

        fakeEngine.setHardwareDecodeEnabled(true)
        assertEquals(true, fakeEngine.hwDecodeEnabled)
        assertEquals("d3d11va", fakeEngine.state.value.decoderStats.hwdecCurrent)
        assertEquals(PlayerDecoderBackend.HARDWARE, fakeEngine.state.value.decoderStats.backend)

        MpvPlayerEngine(headless = true).use { mpvEngine ->
            assertEquals("d3d11va,dxva2", mpvEngine.getPropertyString("hwdec"))
            mpvEngine.setVideoEnabled(true)
            mpvEngine.setHardwareDecodeEnabled(false)
            assertEquals("no", mpvEngine.getPropertyString("hwdec"))
            assertEquals(PlayerDecoderBackend.SOFTWARE, mpvEngine.state.value.decoderStats.backend)

            mpvEngine.setHardwareDecodeEnabled(true)
            assertEquals("d3d11va,dxva2", mpvEngine.getPropertyString("hwdec"))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `observePlatformSettings syncs hwDecode speed danmaku settings and Anime4K plugin presets`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-settings-sync-test")
        val testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            val storage = PortableDataPaths.loadOrInitialize(
                PortableDataPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            )
            val testContext = PlatformContext(
                PortableStorageConfig(
                    rootDir = storage.rootDir.toString(),
                    configDir = storage.configDir.toString(),
                    dbDir = storage.dbDir.toString(),
                    cacheDir = storage.cacheDir.toString(),
                    imageCacheDir = storage.imageCacheDir.toString(),
                    downloadsDir = storage.downloadsDir.toString(),
                    logsDir = storage.logsDir.toString(),
                    configFile = storage.configFile.toString(),
                )
            )
            val pluginHostContext = runCatching { AppRuntimeContext.require() }.getOrElse {
                PlatformContext(AppPaths.resolve()).also { AppRuntimeContext.set(it) }
            }
            PluginManager.initialize(pluginHostContext)
            if (PluginManager.pluginsFlow.value.none { it.plugin is Anime4KPlugin }) {
                PluginManager.register(Anime4KPlugin())
            }

            runBlocking {
                withTimeout(3_000L) {
                    PluginManager.awaitPluginReady("anime4k", awaitContentRules = false)
                }
                val pluginInfoBefore = PluginManager.pluginsFlow.value.first {
                    it.plugin.id == "anime4k"
                }
                val anime4kPlugin = pluginInfoBefore.plugin as Anime4KPlugin
                val previousEnabled = pluginInfoBefore.enabled
                val previousPreset = anime4kPlugin.configState.value.preset
                if (previousEnabled) {
                    PluginManager.setEnabled("anime4k", false)
                }

                val engine = FakeBiliPlayerEngine()
                DesktopPlayerSessionController(
                    engine = engine,
                    storageConfig = storage,
                    observePlatformSettings = true,
                    appContext = testContext,
                ).use { controller ->
                    try {
                        suspend fun awaitCondition(description: String, condition: () -> Boolean) {
                            withTimeout(3_000L) {
                                while (!condition()) {
                                    delay(15L)
                                }
                            }
                            assertTrue(condition(), description)
                        }

                        // 1. Hardware decode sync
                        SettingsManager.setHwDecode(testContext, false)
                        awaitCondition("hwDecode false synced to engine") {
                            engine.hwDecodeEnabled == false
                        }
                        SettingsManager.setHwDecode(testContext, true)
                        awaitCondition("hwDecode true synced to engine") {
                            engine.hwDecodeEnabled == true
                        }

                        // 2. Default playback speed sync (sets live playSpeedPercent = 150)
                        SettingsManager.setDefaultPlaybackSpeed(testContext, 1.5f)
                        awaitCondition("default playback speed 1.5x synced") {
                            engine.state.value.speed == 1.5f &&
                                controller.uiState.value.danmakuStyle.playSpeedPercent == 150
                        }

                        // 3. Danmaku settings sync without overwriting live playSpeedPercent
                        SettingsManager.setDanmakuEnabled(testContext, false)
                        SettingsManager.setDanmakuOpacity(testContext, 0.35f)
                        SettingsManager.setDanmakuFontScale(testContext, 1.25f)
                        SettingsManager.setDanmakuScrollDurationSeconds(testContext, 10f)
                        SettingsManager.setDanmakuStaticDurationSeconds(testContext, 6f)
                        SettingsManager.setDanmakuArea(testContext, 0.75f)
                        SettingsManager.setDanmakuStrokeWidth(testContext, 3.0f)
                        SettingsManager.setDanmakuFontWeight(testContext, 8)
                        SettingsManager.setDanmakuLineHeight(testContext, 1.6f)
                        SettingsManager.setDanmakuMassiveMode(testContext, true)
                        SettingsManager.setDanmakuAllowScroll(testContext, false)
                        SettingsManager.setDanmakuAllowTop(testContext, false)
                        SettingsManager.setDanmakuAllowBottom(testContext, false)
                        SettingsManager.setDanmakuAllowColorful(testContext, false)
                        SettingsManager.setDanmakuAllowSpecial(testContext, false)

                        awaitCondition("danmaku settings synced cleanly") {
                            val ui = controller.uiState.value
                            val style = ui.danmakuStyle
                            !ui.danmakuVisible &&
                                kotlin.math.abs(style.opacity - 0.35f) < 0.01f &&
                                kotlin.math.abs(style.fontScale - 1.25f) < 0.01f &&
                                style.scrollDurationMs == 10_000L &&
                                style.pinnedDurationMs == 6_000L &&
                                kotlin.math.abs(style.displayAreaRatio - 0.75f) < 0.01f &&
                                kotlin.math.abs(style.strokeWidth - 3.0f) < 0.01f &&
                                style.bold &&
                                kotlin.math.abs(style.lineHeightMultiplier - 1.6f) < 0.01f &&
                                style.massiveMode &&
                                !style.blockTypes.allowScroll &&
                                !style.blockTypes.allowTop &&
                                !style.blockTypes.allowBottom &&
                                !style.blockTypes.allowColorful &&
                                !style.blockTypes.allowSpecial
                        }
                        assertEquals(150, controller.uiState.value.danmakuStyle.playSpeedPercent)

                        // 4. Anime4KPlugin enable + preset switching sync
                        anime4kPlugin.setPreset(Anime4KPreset.FAST)
                        PluginManager.setEnabled("anime4k", true)
                        awaitCondition("Anime4K FAST -> EFFICIENCY synced") {
                            controller.uiState.value.anime4KPreset == Anime4KPresetMode.EFFICIENCY &&
                                engine.state.value.activeAnime4KShaders.size == 7
                        }

                        anime4kPlugin.setPreset(Anime4KPreset.QUALITY)
                        awaitCondition("Anime4K QUALITY synced") {
                            controller.uiState.value.anime4KPreset == Anime4KPresetMode.QUALITY &&
                                engine.state.value.activeAnime4KShaders.size == 6
                        }

                        PluginManager.setEnabled("anime4k", false)
                        awaitCondition("Anime4K disabled -> OFF synced") {
                            controller.uiState.value.anime4KPreset == Anime4KPresetMode.OFF &&
                                engine.state.value.activeAnime4KShaders.isEmpty()
                        }
                    } finally {
                        anime4kPlugin.setPreset(previousPreset)
                        PluginManager.setEnabled("anime4k", previousEnabled)
                    }
                }
            }
        } finally {
            Dispatchers.resetMain()
            tempDir.toFile().deleteRecursively()
        }
    }
}
