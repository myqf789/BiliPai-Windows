package com.android.purebilibili.core.player.mpv

import com.android.purebilibili.core.network.CoreDataLog
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackErrorCode
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerDecoderBackend
import com.android.purebilibili.core.player.PlayerDecoderStats
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.sun.jna.Memory
import com.sun.jna.Pointer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.swing.SwingUtilities

object MpvPlayerOptions {
    fun defaultInitOptions(
        headless: Boolean = false,
        windowHandle: Long = 0L,
    ): LinkedHashMap<String, String> = linkedMapOf<String, String>().apply {
        put("vo", if (headless) "null" else "gpu")
        put("gpu-api", "d3d11")
        put("hwdec", "d3d11va,dxva2")
        put("demuxer-max-bytes", "32MiB")
        put("demuxer-max-back-bytes", "16MiB")
        put("keep-open", "yes")
        put("idle", "yes")
        put("force-window", "no")
        put("osc", "no")
        put("osd-level", "0")
        put("ytdl", "no")
        put("sub-auto", "no")
        put("user-agent", DefaultPlaybackHeaders.USER_AGENT)
        put("http-header-fields", formatHttpHeaderFields(DefaultPlaybackHeaders.bilibili()))
        if (headless) {
            put("ao", "null")
        }
        if (windowHandle != 0L) {
            put("wid", windowHandle.toString())
        }
    }

    fun formatHttpHeaderFields(headers: Map<String, String>): String {
        val merged = LinkedHashMap<String, String>()
        merged["Referer"] = DefaultPlaybackHeaders.REFERER
        headers.forEach { (key, value) ->
            if (!key.equals("User-Agent", ignoreCase = true) && key.isNotBlank() && value.isNotBlank()) {
                merged[key.trim()] = value.trim()
            }
        }
        return merged.entries.joinToString(separator = ",") { (k, v) -> "$k: $v" }
    }

    fun extractUserAgent(headers: Map<String, String>): String {
        return headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: DefaultPlaybackHeaders.USER_AGENT
    }

    fun buildEdlUri(segmentUrls: List<String>): String {
        val valid = segmentUrls.filter { it.isNotBlank() }
        require(valid.isNotEmpty()) { "Segmented media source requires at least one URL" }
        return valid.joinToString(separator = ";", prefix = "edl://") { url ->
            val utf8ByteLen = url.encodeToByteArray().size
            "%$utf8ByteLen%$url"
        }
    }
}

class MpvPlayerEngine(
    initialWindowHandle: Long = 0L,
    private val headless: Boolean = false,
    nativeDirOverride: String? = null,
) : BiliPlayerEngine {
    companion object {
        private const val TAG = "MpvPlayerEngine"
        private val instanceIdCounter = AtomicLong(1L)
    }

    private val engineInstanceId = instanceIdCounter.getAndIncrement()
    private val mpv: LibMpvNative = LibMpvLoader.load(nativeDirOverride)
    private val handle: Pointer
    private val closed = AtomicBoolean(false)
    private val commandLock = Any()
    private val commandExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "BiliPai-mpv-cmd-$engineInstanceId").apply {
            isDaemon = true
        }
    }

    private val mutableState = MutableStateFlow(
        PlayerEngineState(
            attachedWindowHandle = initialWindowHandle,
            videoEnabled = !headless,
            decoderStats = PlayerDecoderStats(
                videoOutputDriver = if (headless) "null" else "gpu",
            ),
        )
    )
    override val state: StateFlow<PlayerEngineState> = mutableState.asStateFlow()

    val appliedInitOptions: Map<String, String> = MpvPlayerOptions.defaultInitOptions(
        headless = headless,
        windowHandle = initialWindowHandle,
    )

    @Volatile
    private var pendingAudioUrl: String? = null

    @Volatile
    private var desiredVideoEnabled: Boolean = !headless

    @Volatile
    private var danmakuTrackPath: String? = null

    @Volatile
    private var externalSubtitlePath: String? = null

    private val eventThread: Thread

    init {
        val created = mpv.mpv_create()
            ?: error("mpv_create() returned null")
        var initialized = false
        try {
            appliedInitOptions.forEach { (name, value) ->
                val rc = mpv.mpv_set_option_string(created, name, value)
                if (rc < 0) {
                    CoreDataLog.w(TAG, "mpv_set_option_string($name=$value) failed: ${errorText(rc)}")
                }
            }
            val initRc = mpv.mpv_initialize(created)
            check(initRc >= 0) { "mpv_initialize() failed ($initRc): ${errorText(initRc)}" }
            initialized = true
        } finally {
            if (!initialized) {
                mpv.mpv_destroy(created)
            }
        }
        handle = created

        observeDefaultProperties()
        mpv.mpv_request_log_messages(handle, "warn")

        eventThread = Thread(::runEventLoop, "BiliPai-mpv-events-$engineInstanceId").apply {
            isDaemon = true
            start()
        }
    }

    private fun runCommandOrOffloadEdt(block: () -> Unit) {
        if (closed.get()) return
        if (SwingUtilities.isEventDispatchThread()) {
            runCatching {
                commandExecutor.execute {
                    if (!closed.get()) {
                        synchronized(commandLock) {
                            if (!closed.get()) {
                                block()
                            }
                        }
                    }
                }
            }
        } else {
            synchronized(commandLock) {
                if (!closed.get()) {
                    block()
                }
            }
        }
    }

    fun clientApiVersion(): Long = mpv.mpv_client_api_version()

    fun getPropertyString(name: String): String? {
        if (closed.get()) return null
        val ptr = synchronized(commandLock) {
            if (closed.get()) return null
            mpv.mpv_get_property_string(handle, name)
        } ?: return null
        return try {
            ptr.getString(0, "UTF-8")
        } finally {
            mpv.mpv_free(ptr)
        }
    }

    override fun load(source: PlaybackMediaSource, playWhenReady: Boolean) {
        if (closed.get()) return
        mutableState.update {
            it.copy(
                status = PlayerEngineStatus.LOADING,
                buffering = true,
                playing = false,
                errorCode = 0,
                errorMessage = null,
            )
        }
        runCommandOrOffloadEdt {
            applyRequestHeaders(source.headers)
            setFlagPropertyLocked("pause", !playWhenReady)

            val startSeconds = source.startPositionMs.coerceAtLeast(0L) / 1000.0
            setStringPropertyLocked("start", if (source.startPositionMs > 0L) "+$startSeconds" else "none")
            commandLocked("change-list", "audio-files", "clr", "")
            setStringPropertyLocked("audio-files", "")
            pendingAudioUrl = null

            val targetUri = when (source) {
                is PlaybackMediaSource.Single -> {
                    configureLiveOptionsLocked(lowLatency = false)
                    source.url
                }
                is PlaybackMediaSource.Dash -> {
                    configureLiveOptionsLocked(lowLatency = false)
                    val dashAudio = source.audioUrl?.takeIf { it.isNotBlank() }
                    if (dashAudio != null) {
                        val attachRc = commandLocked("change-list", "audio-files", "set", dashAudio)
                        if (attachRc < 0) {
                            pendingAudioUrl = dashAudio
                        }
                    }
                    source.videoUrl
                }
                is PlaybackMediaSource.Segmented -> {
                    configureLiveOptionsLocked(lowLatency = false)
                    MpvPlayerOptions.buildEdlUri(source.segmentUrls)
                }
                is PlaybackMediaSource.Live -> {
                    configureLiveOptionsLocked(lowLatency = source.lowLatency)
                    source.url
                }
            }

            val rc = commandLocked("loadfile", targetUri, "replace")
            if (rc < 0) {
                val msg = "loadfile failed ($rc): ${errorText(rc)}"
                mutableState.update {
                    it.copy(
                        status = PlayerEngineStatus.FAILED,
                        buffering = false,
                        errorCode = PlaybackErrorCode.IO_UNSPECIFIED,
                        errorMessage = msg,
                    )
                }
            }
        }
    }

    override fun play() {
        if (closed.get()) return
        runCommandOrOffloadEdt {
            setFlagPropertyLocked("pause", false)
        }
    }

    override fun pause() {
        if (closed.get()) return
        runCommandOrOffloadEdt {
            setFlagPropertyLocked("pause", true)
        }
    }

    override fun seekTo(positionMs: Long) {
        if (closed.get()) return
        val seconds = positionMs.coerceAtLeast(0L) / 1000.0
        runCommandOrOffloadEdt {
            commandLocked("seek", seconds.toString(), "absolute")
        }
    }

    override fun setSpeed(speed: Float) {
        if (closed.get()) return
        val normalized = speed.toDouble().coerceIn(0.1, 8.0)
        mutableState.update { it.copy(speed = normalized.toFloat()) }
        runCommandOrOffloadEdt {
            setDoublePropertyLocked("speed", normalized)
        }
    }

    override fun setVolume(volume: Float) {
        if (closed.get()) return
        val clamped = volume.coerceIn(0f, 1.5f)
        mutableState.update { it.copy(volume = clamped) }
        runCommandOrOffloadEdt {
            setDoublePropertyLocked("volume", clamped * 100.0)
        }
    }

    override fun setMute(muted: Boolean) {
        if (closed.get()) return
        mutableState.update { it.copy(muted = muted) }
        runCommandOrOffloadEdt {
            setFlagPropertyLocked("mute", muted)
        }
    }

    override fun setVideoEnabled(enabled: Boolean) {
        if (closed.get()) return
        desiredVideoEnabled = enabled
        val targetVo = if (!enabled || headless) "null" else "gpu"
        mutableState.update { current ->
            current.copy(
                videoEnabled = enabled,
                decoderStats = current.decoderStats.copy(
                    videoOutputDriver = targetVo,
                    backend = if (!enabled) PlayerDecoderBackend.DISABLED else current.decoderStats.backend,
                ),
            )
        }
        runCommandOrOffloadEdt {
            if (!enabled) {
                setStringPropertyLocked("vid", "no")
                setStringPropertyLocked("vo", "null")
            } else {
                setStringPropertyLocked("vo", targetVo)
                setStringPropertyLocked("vid", "auto")
            }
        }
    }

    override fun setHardwareDecodeEnabled(enabled: Boolean) {
        if (closed.get()) return
        val targetHwdec = if (enabled) "d3d11va,dxva2" else "no"
        mutableState.update { current ->
            val updatedHwdec = if (enabled) {
                current.decoderStats.hwdecCurrent.takeUnless { it.equals("no", ignoreCase = true) }.orEmpty()
            } else {
                "no"
            }
            val updatedBackend = when {
                !current.videoEnabled -> PlayerDecoderBackend.DISABLED
                !enabled -> PlayerDecoderBackend.SOFTWARE
                else -> current.decoderStats.backend
            }
            current.copy(
                decoderStats = current.decoderStats.copy(
                    hwdecCurrent = updatedHwdec,
                    backend = updatedBackend,
                ),
            )
        }
        runCommandOrOffloadEdt {
            setStringPropertyLocked("hwdec", targetHwdec)
        }
    }

    override fun setAnime4KShaders(paths: List<String>) {
        if (closed.get()) return
        val cleaned = paths.map { it.trim() }.filter { it.isNotEmpty() }
        mutableState.update { it.copy(activeAnime4KShaders = cleaned) }
        runCommandOrOffloadEdt {
            if (cleaned.isEmpty()) {
                commandLocked("change-list", "glsl-shaders", "clr", "")
                setStringPropertyLocked("glsl-shaders", "")
            } else {
                setStringPropertyLocked("glsl-shaders", cleaned.joinToString(File.pathSeparator))
            }
        }
    }

    override fun addExternalSubtitle(path: String) {
        if (closed.get() || path.isBlank()) return
        externalSubtitlePath = path
        mutableState.update { it.copy(externalSubtitlePath = path, externalSubtitleVisible = true) }
        runCommandOrOffloadEdt {
            commandLocked("sub-add", path, "select")
        }
    }

    override fun setExternalSubtitleVisible(visible: Boolean) {
        if (closed.get()) return
        mutableState.update { it.copy(externalSubtitleVisible = visible) }
        runCommandOrOffloadEdt {
            setStringPropertyLocked("sub-visibility", if (visible) "yes" else "no")
        }
    }

    override fun setDanmakuAssTrack(path: String) {
        if (closed.get() || path.isBlank()) return
        danmakuTrackPath = path
        mutableState.update { it.copy(danmakuAssTrackPath = path) }
        runCommandOrOffloadEdt {
            val mode = if (externalSubtitlePath.isNullOrBlank()) "select" else "auto"
            commandLocked("sub-add", path, mode)
        }
    }

    override fun reloadDanmakuAssTrack() {
        if (closed.get() || danmakuTrackPath.isNullOrBlank()) return
        runCommandOrOffloadEdt {
            commandLocked("sub-reload")
        }
    }

    override fun attachWindowHandle(hwnd: Long) {
        if (closed.get()) return
        if (mutableState.value.attachedWindowHandle == hwnd) return
        mutableState.update { it.copy(attachedWindowHandle = hwnd) }
        runCommandOrOffloadEdt {
            setStringPropertyLocked("wid", if (hwnd != 0L) hwnd.toString() else "0")
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        commandExecutor.shutdown()
        runCatching { commandExecutor.awaitTermination(1_000L, TimeUnit.MILLISECONDS) }
        runCatching { mpv.mpv_wakeup(handle) }
        if (Thread.currentThread() != eventThread) {
            runCatching { eventThread.join(2_000L) }
        }
        synchronized(commandLock) {
            mpv.mpv_terminate_destroy(handle)
        }
        mutableState.update {
            it.copy(
                status = PlayerEngineStatus.RELEASED,
                playing = false,
                buffering = false,
            )
        }
    }

    private fun observeDefaultProperties() {
        val observed = listOf(
            "pause" to MpvFormat.FLAG,
            "paused-for-cache" to MpvFormat.FLAG,
            "time-pos" to MpvFormat.DOUBLE,
            "duration" to MpvFormat.DOUBLE,
            "demuxer-cache-time" to MpvFormat.DOUBLE,
            "speed" to MpvFormat.DOUBLE,
            "volume" to MpvFormat.DOUBLE,
            "mute" to MpvFormat.FLAG,
            "seekable" to MpvFormat.FLAG,
            "eof-reached" to MpvFormat.FLAG,
            "vid" to MpvFormat.STRING,
            "vo" to MpvFormat.STRING,
            "hwdec-current" to MpvFormat.STRING,
            "video-codec" to MpvFormat.STRING,
            "width" to MpvFormat.INT64,
            "height" to MpvFormat.INT64,
            "estimated-vf-fps" to MpvFormat.DOUBLE,
            "frame-drop-count" to MpvFormat.INT64,
        )
        observed.forEachIndexed { index, (name, format) ->
            mpv.mpv_observe_property(handle, (index + 1).toLong(), name, format)
        }
    }

    private fun runEventLoop() {
        while (!closed.get()) {
            val eventPtr = mpv.mpv_wait_event(handle, 0.25) ?: continue
            val event = MpvEvent(eventPtr)
            when (event.event_id) {
                MpvEventId.NONE -> Unit
                MpvEventId.SHUTDOWN -> break
                MpvEventId.LOG_MESSAGE -> handleLogMessage(event.data)
                MpvEventId.START_FILE -> {
                    mutableState.update { it.copy(status = PlayerEngineStatus.LOADING, buffering = true) }
                }
                MpvEventId.FILE_LOADED -> handleFileLoaded()
                MpvEventId.PLAYBACK_RESTART -> {
                    mutableState.update { it.copy(status = PlayerEngineStatus.READY, buffering = false) }
                }
                MpvEventId.END_FILE -> handleEndFile(event.data)
                MpvEventId.PROPERTY_CHANGE -> handlePropertyChange(event.data)
            }
        }
    }

    private fun handleFileLoaded() {
        val audioUrl = pendingAudioUrl
        pendingAudioUrl = null
        synchronized(commandLock) {
            if (!closed.get()) {
                setStringPropertyLocked("start", "none")
                commandLocked("change-list", "audio-files", "clr", "")
                if (!audioUrl.isNullOrBlank()) {
                    commandLocked("audio-add", audioUrl, "select")
                }
                externalSubtitlePath?.let { path ->
                    commandLocked("sub-add", path, "select")
                }
                danmakuTrackPath?.let { path ->
                    val mode = if (externalSubtitlePath.isNullOrBlank()) "select" else "auto"
                    commandLocked("sub-add", path, mode)
                }
            }
        }
        mutableState.update { it.copy(status = PlayerEngineStatus.READY, buffering = false) }
    }

    private fun handleEndFile(dataPtr: Pointer?) {
        if (dataPtr == null) return
        val endFile = MpvEventEndFile(dataPtr)
        when (endFile.reason) {
            MpvEndFileReason.EOF -> {
                mutableState.update {
                    it.copy(status = PlayerEngineStatus.ENDED, playing = false, buffering = false)
                }
            }
            MpvEndFileReason.ERROR -> {
                val msg = errorText(endFile.error)
                mutableState.update {
                    it.copy(
                        status = PlayerEngineStatus.FAILED,
                        playing = false,
                        buffering = false,
                        errorCode = PlaybackErrorCode.IO_UNSPECIFIED,
                        errorMessage = msg,
                    )
                }
            }
            MpvEndFileReason.STOP -> {
                mutableState.update { it.copy(playing = false, buffering = false) }
            }
        }
    }

    private fun handleLogMessage(dataPtr: Pointer?) {
        if (dataPtr == null) return
        val log = MpvEventLogMessage(dataPtr)
        val text = log.text?.trimEnd() ?: return
        if (text.isNotEmpty()) {
            CoreDataLog.w(TAG, "[${log.prefix ?: "mpv"}/${log.level ?: "info"}] $text")
        }
    }

    private fun handlePropertyChange(dataPtr: Pointer?) {
        if (dataPtr == null) return
        val prop = MpvEventProperty(dataPtr)
        val name = prop.name ?: return
        val valuePtr = prop.data
        when (name) {
            "pause" -> if (prop.format == MpvFormat.FLAG && valuePtr != null) {
                val paused = valuePtr.getInt(0) != 0
                mutableState.update {
                    it.copy(
                        playing = !paused && it.status != PlayerEngineStatus.ENDED && it.status != PlayerEngineStatus.FAILED,
                    )
                }
            }
            "paused-for-cache" -> if (prop.format == MpvFormat.FLAG && valuePtr != null) {
                val caching = valuePtr.getInt(0) != 0
                mutableState.update { it.copy(buffering = caching) }
            }
            "time-pos" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val posMs = (valuePtr.getDouble(0).coerceAtLeast(0.0) * 1000.0).toLong()
                mutableState.update { it.copy(positionMs = posMs) }
            }
            "duration" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val durMs = (valuePtr.getDouble(0).coerceAtLeast(0.0) * 1000.0).toLong()
                mutableState.update { it.copy(durationMs = durMs) }
            }
            "demuxer-cache-time" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val cacheMs = (valuePtr.getDouble(0).coerceAtLeast(0.0) * 1000.0).toLong()
                mutableState.update { it.copy(bufferedPositionMs = it.positionMs + cacheMs) }
            }
            "speed" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val spd = valuePtr.getDouble(0).toFloat()
                mutableState.update { it.copy(speed = spd) }
            }
            "volume" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val vol = (valuePtr.getDouble(0) / 100.0).toFloat()
                mutableState.update { it.copy(volume = vol) }
            }
            "mute" -> if (prop.format == MpvFormat.FLAG && valuePtr != null) {
                val isMuted = valuePtr.getInt(0) != 0
                mutableState.update { it.copy(muted = isMuted) }
            }
            "seekable" -> if (prop.format == MpvFormat.FLAG && valuePtr != null) {
                val seekable = valuePtr.getInt(0) != 0
                mutableState.update { it.copy(canSeek = seekable) }
            }
            "eof-reached" -> if (prop.format == MpvFormat.FLAG && valuePtr != null) {
                if (valuePtr.getInt(0) != 0) {
                    mutableState.update { it.copy(status = PlayerEngineStatus.ENDED, playing = false) }
                }
            }
            "vid" -> readStringValue(prop.format, valuePtr)?.let { vidVal ->
                val enabled = !vidVal.equals("no", ignoreCase = true)
                if (enabled == desiredVideoEnabled) {
                    mutableState.update { it.copy(videoEnabled = enabled) }
                }
            }
            "vo" -> readStringValue(prop.format, valuePtr)?.let { voVal ->
                mutableState.update {
                    it.copy(decoderStats = it.decoderStats.copy(videoOutputDriver = voVal))
                }
            }
            "hwdec-current" -> readStringValue(prop.format, valuePtr)?.let { hwdecVal ->
                val backend = when {
                    !mutableState.value.videoEnabled -> PlayerDecoderBackend.DISABLED
                    hwdecVal.isBlank() || hwdecVal.equals("no", ignoreCase = true) -> PlayerDecoderBackend.SOFTWARE
                    else -> PlayerDecoderBackend.HARDWARE
                }
                mutableState.update {
                    it.copy(decoderStats = it.decoderStats.copy(hwdecCurrent = hwdecVal, backend = backend))
                }
            }
            "video-codec" -> readStringValue(prop.format, valuePtr)?.let { codec ->
                mutableState.update {
                    it.copy(decoderStats = it.decoderStats.copy(codecName = codec))
                }
            }
            "width" -> if (prop.format == MpvFormat.INT64 && valuePtr != null) {
                val w = valuePtr.getLong(0).toInt()
                mutableState.update { it.copy(decoderStats = it.decoderStats.copy(width = w)) }
            }
            "height" -> if (prop.format == MpvFormat.INT64 && valuePtr != null) {
                val h = valuePtr.getLong(0).toInt()
                mutableState.update { it.copy(decoderStats = it.decoderStats.copy(height = h)) }
            }
            "estimated-vf-fps" -> if (prop.format == MpvFormat.DOUBLE && valuePtr != null) {
                val fps = valuePtr.getDouble(0)
                mutableState.update { it.copy(decoderStats = it.decoderStats.copy(fps = fps)) }
            }
            "frame-drop-count" -> if (prop.format == MpvFormat.INT64 && valuePtr != null) {
                val drops = valuePtr.getLong(0)
                mutableState.update { it.copy(decoderStats = it.decoderStats.copy(droppedFrames = drops)) }
            }
        }
    }

    private fun readStringValue(format: Int, ptr: Pointer?): String? {
        if (format != MpvFormat.STRING || ptr == null) return null
        val strPtr = ptr.getPointer(0) ?: return null
        return strPtr.getString(0, "UTF-8")
    }

    private fun applyRequestHeaders(headers: Map<String, String>) {
        val ua = MpvPlayerOptions.extractUserAgent(headers)
        val headerFields = MpvPlayerOptions.formatHttpHeaderFields(headers)
        setStringPropertyLocked("user-agent", ua)
        setStringPropertyLocked("http-header-fields", headerFields)
    }

    private fun configureLiveOptionsLocked(lowLatency: Boolean) {
        if (lowLatency) {
            setStringPropertyLocked("demuxer-readahead-secs", "2")
        } else {
            setStringPropertyLocked("demuxer-readahead-secs", "20")
        }
    }

    private fun commandLocked(vararg args: String): Int {
        return mpv.mpv_command(handle, utf8CommandArgs(*args))
    }

    private fun setStringPropertyLocked(name: String, value: String): Int {
        return mpv.mpv_set_property_string(handle, name, value)
    }

    private fun setFlagPropertyLocked(name: String, value: Boolean): Int {
        val mem = Memory(4)
        mem.setInt(0, if (value) 1 else 0)
        return mpv.mpv_set_property(handle, name, MpvFormat.FLAG, mem)
    }

    private fun setDoublePropertyLocked(name: String, value: Double): Int {
        val mem = Memory(8)
        mem.setDouble(0, value)
        return mpv.mpv_set_property(handle, name, MpvFormat.DOUBLE, mem)
    }

    private fun errorText(code: Int): String = mpv.mpv_error_string(code) ?: "mpv error $code"
}
