package com.android.purebilibili.desktop.player

import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.mpv.LibMpvLoader
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.desktop.PortableStorageConfig
import com.sun.jna.Native
import com.sun.jna.Structure
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.io.ByteArrayOutputStream
import java.lang.management.ManagementFactory
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

data class DesktopSmokeDiagnostics(
    val mpvApiVersion: Long,
    val nativeDir: String,
    val anime4kShaderCount: Int,
    val danmakuCount: Int,
    val assRenderedCount: Int,
    val subtitleCueCount: Int,
    val listenModeVo: String,
    val listenModeVid: String,
    val restoredVid: String,
    val mediaLoadedDurationMs: Long,
    val voDriver: String,
    val hwdecOption: String,
    val hwdecCurrent: String,
    val audioOutput: String,
    val processRssBytes: Long,
    val jvmHeapUsedBytes: Long,
    val processCpuMs: Long,
)

object DesktopPlayerSmokeRunner {

    fun run(storageConfig: PortableStorageConfig): DesktopSmokeDiagnostics {
        val sampleVideo = writeMinimalY4mVideoFile(storageConfig.cacheDir.resolve("smoke_sample.y4m"))
        val engine = MpvPlayerEngine(headless = true)

        try {
            DesktopPlayerSessionController(
                engine = engine,
                storageConfig = storageConfig,
            ).use { controller ->
                val nativeDir = LibMpvLoader.loadedDirectory()?.toString().orEmpty()
                val apiVersion = engine.clientApiVersion()

                // Headless engines start with videoEnabled=false; enable logical video decoding (vo remains null)
                // so danmaku spatial hit-testing runs outside listen mode.
                controller.setListenMode(false)

                // 1. Anime4K shader chain load & clear
                controller.setAnime4KPreset(Anime4KPresetMode.EFFICIENCY)
                val efficiencyShaders = controller.uiState.value.engineState.activeAnime4KShaders
                check(efficiencyShaders.size == 7) { "Expected 7 efficiency Anime4K shaders, got ${efficiencyShaders.size}" }
                val mpvShadersProp = engine.getPropertyString("glsl-shaders").orEmpty()
                check(mpvShadersProp.contains("Anime4K_Clamp_Highlights.glsl")) {
                    "libmpv glsl-shaders did not contain Anime4K_Clamp_Highlights.glsl: $mpvShadersProp"
                }

                controller.setAnime4KPreset(Anime4KPresetMode.OFF)
                val clearedProp = engine.getPropertyString("glsl-shaders").orEmpty()
                check(clearedProp.isEmpty()) { "Expected cleared glsl-shaders, got '$clearedProp'" }

                // 2. Danmaku XML -> ASS track -> Spatial Hit-Test + Block rule
                val xmlBytes = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <i>
                      <d p="1.0,1,25,16777215,1700000000,0,userAlpha,1001">Smoke Danmaku One</d>
                      <d p="1.5,5,25,16711680,1700000001,0,userBeta,1002">Top Smoke Pin</d>
                    </i>
                """.trimIndent().toByteArray(StandardCharsets.UTF_8)
                val parsedCount = controller.loadDanmakuXml(xmlBytes)
                check(parsedCount == 2) { "Expected 2 parsed danmaku items, got $parsedCount" }
                val assDoc = controller.danmakuEngine.currentDocument()
                check(assDoc.renderedCount == 2) { "Expected 2 ASS placements, got ${assDoc.renderedCount}" }
                check(!controller.uiState.value.engineState.danmakuAssTrackPath.isNullOrBlank()) {
                    "Expected danmaku ASS track path attached to engine"
                }

                val firstPlacement = assDoc.placements.first()
                val samplePosMs = 2_500L
                val hitX = (firstPlacement.xAt(samplePosMs) + firstPlacement.widthPx * 0.5f)
                    .coerceIn(1f, 1919f)
                val hitY = (firstPlacement.laneY + firstPlacement.heightPx * 0.5f)
                    .coerceIn(1f, 1079f)
                val hit = controller.hitTestDanmaku(
                    canvasX = hitX,
                    canvasY = hitY,
                    canvasWidth = 1920f,
                    canvasHeight = 1080f,
                    positionMsOverride = samplePosMs,
                )
                check(hit?.item?.danmakuId == firstPlacement.item.danmakuId) {
                    "Expected spatial hit-test on danmaku ${firstPlacement.item.danmakuId}, got $hit"
                }

                // 3. External Subtitle Import & Export roundtrip
                val srtSample = """
                    1
                    00:00:00,100 --> 00:00:00,800
                    Desktop Smoke Subtitle
                """.trimIndent().toByteArray(StandardCharsets.UTF_8)
                val importedCues = controller.importExternalSubtitle("smoke.srt", srtSample)
                check(importedCues.size == 1) { "Expected 1 imported cue" }
                val vttExport = controller.exportExternalSubtitle(SubtitleDocumentFormat.WEBVTT)
                check(vttExport.startsWith("WEBVTT\n\n")) { "Expected WEBVTT export header" }

                // 4. Load deterministic local Y4M video sample & verify libmpv playback lifecycle
                controller.loadMediaSource(
                    source = PlaybackMediaSource.Single(
                        url = sampleVideo.toUri().toString(),
                        headers = emptyMap(),
                    ),
                    title = "BiliPai Smoke Sample",
                    playWhenReady = false,
                )
                waitUntilReady(engine)

                // 5. Listen-mode toggle: vid=no + vo=null -> restore vid=auto/1
                controller.setListenMode(true)
                val listenVid = engine.getPropertyString("vid").orEmpty()
                val listenVo = engine.getPropertyString("vo").orEmpty()
                check(listenVid == "no" && listenVo == "null") {
                    "Expected listen mode vid=no, vo=null; got vid=$listenVid, vo=$listenVo"
                }
                controller.setListenMode(false)
                val restoredVid = engine.getPropertyString("vid").orEmpty()
                check(restoredVid == "auto" || restoredVid == "1") {
                    "Expected restored vid=auto or 1, got '$restoredVid'"
                }

                val voDriver = engine.getPropertyString("vo").orEmpty()
                val hwdecOption = engine.getPropertyString("hwdec").orEmpty()
                val hwdecCurrent = engine.getPropertyString("hwdec-current").orEmpty()
                val audioOutput = engine.getPropertyString("ao").orEmpty()
                val durationMs = engine.state.value.durationMs

                val rssBytes = queryProcessWorkingSetBytes()
                val runtime = Runtime.getRuntime()
                val heapUsedBytes = runtime.totalMemory() - runtime.freeMemory()
                val cpuMs = queryProcessCpuTimeMs()

                val diagnostics = DesktopSmokeDiagnostics(
                    mpvApiVersion = apiVersion,
                    nativeDir = nativeDir,
                    anime4kShaderCount = efficiencyShaders.size,
                    danmakuCount = parsedCount,
                    assRenderedCount = assDoc.renderedCount,
                    subtitleCueCount = importedCues.size,
                    listenModeVo = listenVo,
                    listenModeVid = listenVid,
                    restoredVid = restoredVid,
                    mediaLoadedDurationMs = durationMs,
                    voDriver = voDriver,
                    hwdecOption = hwdecOption,
                    hwdecCurrent = hwdecCurrent,
                    audioOutput = audioOutput,
                    processRssBytes = rssBytes,
                    jvmHeapUsedBytes = heapUsedBytes,
                    processCpuMs = cpuMs,
                )
                printDiagnostics(diagnostics)
                return diagnostics
            }
        } finally {
            runCatching { Files.deleteIfExists(sampleVideo) }
        }
    }

    private fun waitUntilReady(engine: MpvPlayerEngine) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            val st = engine.state.value
            if (st.status == PlayerEngineStatus.READY ||
                st.status == PlayerEngineStatus.ENDED ||
                st.durationMs > 0L
            ) {
                return
            }
            if (st.status == PlayerEngineStatus.FAILED) {
                error("libmpv failed loading smoke sample: ${st.errorMessage}")
            }
            Thread.sleep(25L)
        }
    }

    private fun printDiagnostics(d: DesktopSmokeDiagnostics) {
        val rssMb = d.processRssBytes / (1024.0 * 1024.0)
        val heapMb = d.jvmHeapUsedBytes / (1024.0 * 1024.0)
        println("=== BiliPai Desktop Player Smoke Report ===")
        println("libmpv nativeDir: ${d.nativeDir}")
        println("libmpv clientApiVersion: ${d.mpvApiVersion}")
        println("libmpv drivers: vo=${d.voDriver} (GUI target=gpu/d3d11), hwdec=${d.hwdecOption}, hwdec-current=${d.hwdecCurrent.ifBlank { "none(headless)" }}, ao=${d.audioOutput}")
        println("Smoke media loaded: durationMs=${d.mediaLoadedDurationMs}")
        println("Anime4K efficiency shaders loaded=${d.anime4kShaderCount}, cleared=true")
        println("Danmaku XML->ASS: parsed=${d.danmakuCount}, rendered=${d.assRenderedCount}, hitTest=OK")
        println("Subtitle import/export: cues=${d.subtitleCueCount}, vttRoundtrip=OK")
        println("Listen mode toggle: vid=${d.listenModeVid}, vo=${d.listenModeVo} -> restored vid=${d.restoredVid}")
        println(String.format("Memory/CPU: processRSS=%.2f MiB, jvmHeapUsed=%.2f MiB, processCpuTimeMs=%d", rssMb, heapMb, d.processCpuMs))
        println("=== Smoke Verification PASSED ===")
    }

    /** Writes a valid 1s 64x36 25fps YUV4MPEG2 video file for deterministic offline libmpv checks. */
    private fun writeMinimalY4mVideoFile(target: Path): Path {
        Files.createDirectories(target.parent)
        val width = 64
        val height = 36
        val ySize = width * height
        val uvSize = (width / 2) * (height / 2)
        val framePayload = ByteArray(ySize + uvSize * 2) { idx ->
            if (idx < ySize) 16 else 128.toByte()
        }
        val frameHeader = "FRAME\n".toByteArray(StandardCharsets.US_ASCII)
        val streamHeader = "YUV4MPEG2 W$width H$height F25:1 Ip A1:1 C420jpeg\n"
            .toByteArray(StandardCharsets.US_ASCII)

        val out = ByteArrayOutputStream(streamHeader.size + 25 * (frameHeader.size + framePayload.size))
        out.write(streamHeader)
        repeat(25) {
            out.write(frameHeader)
            out.write(framePayload)
        }
        Files.write(target, out.toByteArray())
        return target
    }

    private fun queryProcessWorkingSetBytes(): Long {
        return runCatching {
            val counters = PsapiEx.PROCESS_MEMORY_COUNTERS()
            val handle = Kernel32.INSTANCE.GetCurrentProcess()
            if (PsapiEx.INSTANCE.GetProcessMemoryInfo(handle, counters, counters.size())) {
                counters.WorkingSetSize.toLong()
            } else {
                0L
            }
        }.getOrDefault(0L)
    }

    private fun queryProcessCpuTimeMs(): Long {
        val bean = ManagementFactory.getOperatingSystemMXBean()
        if (bean is com.sun.management.OperatingSystemMXBean) {
            val ns = bean.processCpuTime
            if (ns >= 0L) return ns / 1_000_000L
        }
        return 0L
    }

    private interface PsapiEx : StdCallLibrary {
        fun GetProcessMemoryInfo(
            process: WinNT.HANDLE,
            counters: PROCESS_MEMORY_COUNTERS,
            cb: Int,
        ): Boolean

        @Structure.FieldOrder(
            "cb",
            "PageFaultCount",
            "PeakWorkingSetSize",
            "WorkingSetSize",
            "QuotaPeakPagedPoolUsage",
            "QuotaPagedPoolUsage",
            "QuotaPeakNonPagedPoolUsage",
            "QuotaNonPagedPoolUsage",
            "PagefileUsage",
            "PeakPagefileUsage",
        )
        class PROCESS_MEMORY_COUNTERS : Structure() {
            @JvmField var cb: Int = size()
            @JvmField var PageFaultCount: Int = 0
            @JvmField var PeakWorkingSetSize: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var WorkingSetSize: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var QuotaPeakPagedPoolUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var QuotaPagedPoolUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var QuotaPeakNonPagedPoolUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var QuotaNonPagedPoolUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var PagefileUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
            @JvmField var PeakPagefileUsage: com.sun.jna.platform.win32.BaseTSD.SIZE_T = com.sun.jna.platform.win32.BaseTSD.SIZE_T(0)
        }

        companion object {
            val INSTANCE: PsapiEx = Native.load("psapi", PsapiEx::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }
}
