package com.android.purebilibili.desktop.player

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.player.Anime4KController
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.core.player.PlayerEngineAnime4KController
import com.android.purebilibili.core.player.PlayerEngineState
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.SystemMediaBridge
import com.android.purebilibili.core.player.SystemMediaCommand
import com.android.purebilibili.core.player.SystemMediaMetadata
import com.android.purebilibili.core.player.SystemMediaPlaybackState
import com.android.purebilibili.core.player.NoOpSystemMediaBridge
import com.android.purebilibili.core.player.dash.buildLocalDashManifest
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.danmaku.engine.AssDanmakuDocument
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_SCROLL
import com.android.purebilibili.danmaku.engine.DanmakuBlockTypes
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuStyleConfig
import com.android.purebilibili.danmaku.engine.DanmakuWindow
import com.android.purebilibili.danmaku.engine.DesktopLibAssDanmakuEngine
import com.android.purebilibili.danmaku.engine.PlatformLongSupplier
import com.android.purebilibili.danmaku.parser.DanmakuParser
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.getBestAudio
import com.android.purebilibili.data.model.response.getBestVideo
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.desktop.PortableStorageConfig
import com.android.purebilibili.feature.plugin.Anime4KPlugin
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import com.android.purebilibili.feature.video.danmaku.normalizeDanmakuOpacity
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuPinnedDurationMillis
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuScrollDurationMillis
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicLong

data class DesktopQualityOption(
    val qualityId: Int,
    val label: String,
    val codecs: String,
    val bandwidth: Int,
    val videoUrl: String,
    val backupUrls: List<String> = emptyList(),
)

data class DesktopAudioOption(
    val audioId: Int,
    val label: String,
    val codecs: String,
    val bandwidth: Int,
    val audioUrl: String,
    val backupUrls: List<String> = emptyList(),
)

data class DesktopCdnOption(
    val index: Int,
    val host: String,
    val displayName: String,
    val videoUrl: String,
    val audioUrl: String? = null,
)

data class DesktopDanmakuHitResult(
    val item: DanmakuItem,
    val normalizedX: Float,
    val normalizedY: Float,
    val positionMs: Long,
)

data class DesktopDanmakuMenuState(
    val item: DanmakuItem,
    val screenX: Int,
    val screenY: Int,
    val liked: Boolean,
)

data class DesktopPlaybackHooks(
    val onQualitySelected: (DesktopQualityOption) -> Unit = {},
    val onAudioSelected: (DesktopAudioOption) -> Unit = {},
    val onCdnSelected: (DesktopCdnOption) -> Unit = {},
    val onLikeDanmaku: (DanmakuItem) -> Unit = {},
    val onCopyDanmaku: (DanmakuItem, String) -> Unit = { _, _ -> },
    val onBlockDanmaku: (DanmakuItem) -> Unit = {},
    val onRecallDanmaku: (DanmakuItem) -> Unit = {},
    val onToggleFullscreen: (Boolean) -> Unit = {},
    val onNextTrack: () -> Unit = {},
    val onPreviousTrack: () -> Unit = {},
)

data class DesktopPlayerUiState(
    val engineState: PlayerEngineState = PlayerEngineState(),
    val title: String = "BiliPai Desktop Player",
    val bvid: String = "",
    val cid: Long = 0L,
    val listenMode: Boolean = false,
    val anime4KPreset: Anime4KPresetMode = Anime4KPresetMode.OFF,
    val danmakuVisible: Boolean = true,
    val danmakuStyle: DanmakuStyleConfig = DanmakuStyleConfig(opacity = DANMAKU_DEFAULT_OPACITY),
    val danmakuCount: Int = 0,
    val likedDanmakuIds: Set<Long> = emptySet(),
    val blockedUserHashes: Set<String> = emptySet(),
    val recalledDanmakuIds: Set<Long> = emptySet(),
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val subtitleTrackName: String? = null,
    val subtitleOffsetMs: Long = 0L,
    val qualityOptions: List<DesktopQualityOption> = emptyList(),
    val selectedQualityId: Int? = null,
    val audioOptions: List<DesktopAudioOption> = emptyList(),
    val selectedAudioId: Int? = null,
    val cdnOptions: List<DesktopCdnOption> = emptyList(),
    val selectedCdnIndex: Int = 0,
    val isFullscreen: Boolean = false,
    val longPressBoostActive: Boolean = false,
    val activeDanmakuMenu: DesktopDanmakuMenuState? = null,
    val statusBanner: String? = null,
)

class DesktopPlayerSessionController(
    val engine: BiliPlayerEngine,
    val storageConfig: PortableStorageConfig = PortableDataPaths.resolve(),
    private val anime4KOverrideDir: String? = null,
    private val hooks: DesktopPlaybackHooks = DesktopPlaybackHooks(),
    private val progressManager: PlaybackProgressManager = PlaybackProgressManager(),
    danmakuEngineOverride: DesktopLibAssDanmakuEngine? = null,
    val systemMediaBridge: SystemMediaBridge = NoOpSystemMediaBridge,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val observePlatformSettings: Boolean = false,
    private val appContext: PlatformContext? = null,
) : AutoCloseable {

    val anime4KController: Anime4KController = PlayerEngineAnime4KController(engine)

    val danmakuEngine: DesktopLibAssDanmakuEngine = danmakuEngineOverride ?: DesktopLibAssDanmakuEngine(
        initialStyleConfig = DanmakuStyleConfig(opacity = DANMAKU_DEFAULT_OPACITY),
        cacheDir = storageConfig.cacheDir.resolve("danmaku"),
        assFileName = "active_danmaku.ass",
        flushAssToDisk = true,
        onAssTrackUpdated = { assPath, doc ->
            syncDanmakuTrackToEngine(assPath, doc)
        },
    )

    val shortcutController = DesktopKeyboardShortcutController()

    private val mutableUiState = MutableStateFlow(
        DesktopPlayerUiState(
            engineState = engine.state.value,
            listenMode = !engine.state.value.videoEnabled,
        )
    )
    val uiState: StateFlow<DesktopPlayerUiState> = mutableUiState.asStateFlow()

    private val localDanmakuIdCounter = AtomicLong(-1L)
    private val danmakuStyleLock = Any()
    private var userDanmakuStyle: DanmakuStyleConfig = DanmakuStyleConfig(opacity = DANMAKU_DEFAULT_OPACITY)
    private var loadedDanmakuItems: List<DanmakuItem> = emptyList()
    private var activePlayUrlData: PlayUrlData? = null
    private var activeRawSubtitleText: String? = null
    private var speedBeforeBoost: Float = 1f
    private var volumeBeforeMute: Float = 1f
    @Volatile
    private var closed = false

    init {
        val resolvedContext = appContext ?: runCatching { AppRuntimeContext.require() }.getOrElse { PlatformContext.Default }
        runCatching { progressManager.init(resolvedContext) }
        danmakuEngine.setPlaybackPositionProvider(PlatformLongSupplier { engine.state.value.positionMs })

        systemMediaBridge.setCommandHandler { command, positionMs ->
            when (command) {
                SystemMediaCommand.PLAY -> play()
                SystemMediaCommand.PAUSE -> pause()
                SystemMediaCommand.TOGGLE_PLAY_PAUSE -> togglePlayPause()
                SystemMediaCommand.NEXT -> hooks.onNextTrack()
                SystemMediaCommand.PREVIOUS -> hooks.onPreviousTrack()
                SystemMediaCommand.STOP -> pause()
                SystemMediaCommand.SEEK_TO -> if (positionMs != null) seekTo(positionMs)
            }
        }

        scope.launch(Dispatchers.Unconfined) {
            engine.state.collect { engineState ->
                mutableUiState.update { current ->
                    current.copy(
                        engineState = engineState,
                        listenMode = !engineState.videoEnabled,
                    )
                }
                systemMediaBridge.updatePlaybackState(
                    SystemMediaPlaybackState(
                        playing = engineState.playing,
                        positionMs = engineState.positionMs,
                        durationMs = engineState.durationMs,
                        rate = engineState.speed,
                    )
                )
            }
        }

        if (observePlatformSettings && !closed) {
            observeSettingsFlows(resolvedContext)
        }
    }

    fun attachWindowHandle(hwnd: Long) {
        engine.attachWindowHandle(hwnd)
    }

    fun loadMediaSource(
        source: PlaybackMediaSource,
        title: String,
        bvid: String = "",
        cid: Long = 0L,
        playWhenReady: Boolean = true,
    ) {
        activePlayUrlData = null
        mutableUiState.update {
            it.copy(
                title = title,
                bvid = bvid,
                cid = cid,
                qualityOptions = emptyList(),
                selectedQualityId = null,
                audioOptions = emptyList(),
                selectedAudioId = null,
                cdnOptions = emptyList(),
                selectedCdnIndex = 0,
                activeDanmakuMenu = null,
                statusBanner = null,
            )
        }
        engine.load(source, playWhenReady = playWhenReady)
        danmakuEngine.start(source.startPositionMs)
        systemMediaBridge.updateMetadata(
            SystemMediaMetadata(
                title = title,
                artist = if (bvid.isNotBlank()) "Bilibili · $bvid" else "Bilibili",
                durationMs = engine.state.value.durationMs,
            )
        )
    }

    /** Loads split-track offline cache (`video.mp4` + optional `audio.m4a`) directly via libmpv without remuxing. */
    fun loadOfflineSplitTracks(
        videoFilePath: String,
        audioFilePath: String?,
        title: String,
        bvid: String = "",
        cid: Long = 0L,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean = true,
    ) {
        val cleanAudio = audioFilePath?.trim()?.takeIf { it.isNotEmpty() }
        val source = if (cleanAudio != null) {
            PlaybackMediaSource.Dash(
                videoUrl = videoFilePath,
                audioUrl = cleanAudio,
                headers = emptyMap(),
                startPositionMs = startPositionMs,
            )
        } else {
            PlaybackMediaSource.Single(
                url = videoFilePath,
                headers = emptyMap(),
                startPositionMs = startPositionMs,
            )
        }
        loadMediaSource(
            source = source,
            title = title,
            bvid = bvid,
            cid = cid,
            playWhenReady = playWhenReady,
        )
    }

    fun loadPlayUrlData(
        playUrlData: PlayUrlData,
        title: String,
        bvid: String = "",
        cid: Long = 0L,
        startPositionMs: Long = 0L,
        preferredQualityId: Int = 80,
        preferredAudioId: Int = -1,
        playWhenReady: Boolean = true,
    ) {
        activePlayUrlData = playUrlData
        val dash = playUrlData.dash
        if (dash != null && dash.video.isNotEmpty()) {
            val formatDescriptions = playUrlData.supportFormats.orEmpty()
                .associateBy({ it.quality }, { it.newDescription.ifBlank { it.displayDesc.ifBlank { it.description } } })

            val qualityOptions = dash.video
                .filter { it.id > 0 && it.getValidUrl().isNotBlank() }
                .groupBy { it.id }
                .entries
                .sortedByDescending { it.key }
                .map { (qualityId, variants) ->
                    val best = variants.first()
                    val desc = formatDescriptions[qualityId]?.takeIf { it.isNotBlank() } ?: "${qualityId}P"
                    DesktopQualityOption(
                        qualityId = qualityId,
                        label = desc,
                        codecs = best.codecs,
                        bandwidth = best.bandwidth,
                        videoUrl = best.getValidUrl(),
                        backupUrls = best.backupUrl.orEmpty(),
                    )
                }

            val allAudioTracks = collectAllDashAudioTracks(playUrlData)
            val audioOptions = allAudioTracks.map { track ->
                DesktopAudioOption(
                    audioId = track.id,
                    label = resolveAudioTrackLabel(track),
                    codecs = track.codecs,
                    bandwidth = track.bandwidth,
                    audioUrl = track.getValidUrl(),
                    backupUrls = track.backupUrl.orEmpty(),
                )
            }

            val selectedVideo = dash.getBestVideo(
                targetQn = preferredQualityId,
                isHevcSupported = true,
                isAv1Supported = true,
            ) ?: dash.video.firstOrNull { it.getValidUrl().isNotBlank() }
            val selectedAudio = dash.getBestAudio(preferQuality = preferredAudioId)
                ?: allAudioTracks.firstOrNull()

            val cdnOptions = buildCdnOptions(selectedVideo, selectedAudio)
            val chosenVideoUrl = cdnOptions.firstOrNull()?.videoUrl ?: selectedVideo?.getValidUrl().orEmpty()
            val chosenAudioUrl = cdnOptions.firstOrNull()?.audioUrl ?: selectedAudio?.getValidUrl()
            val manifest = buildLocalDashManifest(
                durationMs = playUrlData.timelength,
                minBufferTimeMs = (dash.minBufferTime * 1000f).toLong().coerceAtLeast(1500L),
                videoTracks = listOfNotNull(selectedVideo),
                audioTracks = listOfNotNull(selectedAudio),
            )

            mutableUiState.update {
                it.copy(
                    title = title,
                    bvid = bvid,
                    cid = cid,
                    qualityOptions = qualityOptions,
                    selectedQualityId = selectedVideo?.id,
                    audioOptions = audioOptions,
                    selectedAudioId = selectedAudio?.id,
                    cdnOptions = cdnOptions,
                    selectedCdnIndex = 0,
                    activeDanmakuMenu = null,
                    statusBanner = null,
                )
            }

            engine.load(
                PlaybackMediaSource.Dash(
                    videoUrl = chosenVideoUrl,
                    audioUrl = chosenAudioUrl,
                    headers = DefaultPlaybackHeaders.bilibili(),
                    startPositionMs = startPositionMs,
                    videoQualityId = selectedVideo?.id ?: preferredQualityId,
                    audioQualityId = selectedAudio?.id ?: preferredAudioId,
                    manifestXml = manifest,
                ),
                playWhenReady = playWhenReady,
            )
            danmakuEngine.start(startPositionMs)
            systemMediaBridge.updateMetadata(
                SystemMediaMetadata(
                    title = title,
                    artist = if (bvid.isNotBlank()) "Bilibili · $bvid" else "Bilibili",
                    durationMs = playUrlData.timelength.coerceAtLeast(0L),
                )
            )
            return
        }

        val durls = playUrlData.durl.orEmpty().filter { it.url.isNotBlank() }
        if (durls.isNotEmpty()) {
            val source = if (durls.size == 1) {
                PlaybackMediaSource.Single(
                    url = durls.first().url,
                    headers = DefaultPlaybackHeaders.bilibili(),
                    startPositionMs = startPositionMs,
                )
            } else {
                PlaybackMediaSource.Segmented(
                    segmentUrls = durls.map { it.url },
                    headers = DefaultPlaybackHeaders.bilibili(),
                    startPositionMs = startPositionMs,
                    segmentDurationsMs = durls.map { it.length },
                )
            }
            loadMediaSource(source, title = title, bvid = bvid, cid = cid, playWhenReady = playWhenReady)
        }
    }

    fun selectQuality(qualityId: Int) {
        val current = mutableUiState.value
        if (current.selectedQualityId == qualityId) return
        val option = current.qualityOptions.firstOrNull { it.qualityId == qualityId } ?: return
        val engineSnapshot = engine.state.value
        val resumeMs = engineSnapshot.positionMs
        val selectedAudio = current.audioOptions.firstOrNull { it.audioId == current.selectedAudioId }
            ?: current.audioOptions.firstOrNull()
        val cdns = buildCdnOptionsFromUrls(
            videoUrls = (listOf(option.videoUrl) + option.backupUrls).distinct(),
            audioUrls = selectedAudio?.let { (listOf(it.audioUrl) + it.backupUrls).distinct() }.orEmpty(),
        )
        mutableUiState.update {
            it.copy(
                selectedQualityId = qualityId,
                cdnOptions = cdns,
                selectedCdnIndex = 0,
                statusBanner = "已切换画质: ${option.label}",
            )
        }
        hooks.onQualitySelected(option)
        engine.load(
            PlaybackMediaSource.Dash(
                videoUrl = cdns.firstOrNull()?.videoUrl ?: option.videoUrl,
                audioUrl = cdns.firstOrNull()?.audioUrl ?: selectedAudio?.audioUrl,
                headers = DefaultPlaybackHeaders.bilibili(),
                startPositionMs = resumeMs,
                videoQualityId = qualityId,
                audioQualityId = selectedAudio?.audioId ?: -1,
            ),
            playWhenReady = engineSnapshot.playing,
        )
    }

    fun selectAudioTrack(audioId: Int) {
        val current = mutableUiState.value
        if (current.selectedAudioId == audioId) return
        val option = current.audioOptions.firstOrNull { it.audioId == audioId } ?: return
        val selectedQuality = current.qualityOptions.firstOrNull { it.qualityId == current.selectedQualityId }
            ?: current.qualityOptions.firstOrNull()
            ?: return
        val engineSnapshot = engine.state.value
        val resumeMs = engineSnapshot.positionMs
        val cdns = buildCdnOptionsFromUrls(
            videoUrls = (listOf(selectedQuality.videoUrl) + selectedQuality.backupUrls).distinct(),
            audioUrls = (listOf(option.audioUrl) + option.backupUrls).distinct(),
        )
        val chosenCdn = cdns.getOrElse(current.selectedCdnIndex) { cdns.first() }
        mutableUiState.update {
            it.copy(
                selectedAudioId = audioId,
                cdnOptions = cdns,
                statusBanner = "已切换音轨: ${option.label}",
            )
        }
        hooks.onAudioSelected(option)
        engine.load(
            PlaybackMediaSource.Dash(
                videoUrl = chosenCdn.videoUrl,
                audioUrl = chosenCdn.audioUrl ?: option.audioUrl,
                headers = DefaultPlaybackHeaders.bilibili(),
                startPositionMs = resumeMs,
                videoQualityId = selectedQuality.qualityId,
                audioQualityId = audioId,
            ),
            playWhenReady = engineSnapshot.playing,
        )
    }

    fun selectCdn(index: Int) {
        val current = mutableUiState.value
        if (current.selectedCdnIndex == index) return
        val cdn = current.cdnOptions.getOrNull(index) ?: return
        val engineSnapshot = engine.state.value
        val resumeMs = engineSnapshot.positionMs
        mutableUiState.update {
            it.copy(
                selectedCdnIndex = index,
                statusBanner = "已切换线路: ${cdn.displayName}",
            )
        }
        hooks.onCdnSelected(cdn)
        engine.load(
            PlaybackMediaSource.Dash(
                videoUrl = cdn.videoUrl,
                audioUrl = cdn.audioUrl,
                headers = DefaultPlaybackHeaders.bilibili(),
                startPositionMs = resumeMs,
                videoQualityId = current.selectedQualityId ?: 0,
                audioQualityId = current.selectedAudioId ?: -1,
            ),
            playWhenReady = engineSnapshot.playing,
        )
    }

    fun togglePlayPause() {
        if (engine.state.value.playing) {
            engine.pause()
            danmakuEngine.pause()
        } else {
            engine.play()
            danmakuEngine.start(engine.state.value.positionMs)
        }
    }

    fun play() {
        engine.play()
        danmakuEngine.start(engine.state.value.positionMs)
    }

    fun pause() {
        engine.pause()
        danmakuEngine.pause()
    }

    fun seekTo(positionMs: Long) {
        val duration = engine.state.value.durationMs
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        engine.seekTo(clamped)
        danmakuEngine.seekTo(clamped)
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(engine.state.value.positionMs + deltaMs)
    }

    fun seekPodcastStep(forward: Boolean) {
        seekRelative(if (forward) PODCAST_SEEK_STEP_MS else -PODCAST_SEEK_STEP_MS)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.1f, 8.0f)
        if (!mutableUiState.value.longPressBoostActive) {
            speedBeforeBoost = clamped
        }
        engine.setSpeed(clamped)
        // Preserve user danmaku style (including custom opacity) when adjusting playback speed.
        val speedPercent = (clamped * 100f).toInt().coerceIn(25, 400)
        synchronized(danmakuStyleLock) {
            if (userDanmakuStyle.playSpeedPercent != speedPercent) {
                userDanmakuStyle = userDanmakuStyle.copy(playSpeedPercent = speedPercent)
                mutableUiState.update { it.copy(danmakuStyle = userDanmakuStyle) }
                applyEffectiveDanmakuStyle()
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        if (clamped > 0f) {
            volumeBeforeMute = clamped
        }
        engine.setVolume(clamped)
        if (clamped > 0f && engine.state.value.muted) {
            engine.setMute(false)
        }
    }

    fun adjustVolume(delta: Float) {
        val base = if (engine.state.value.muted) 0f else engine.state.value.volume
        setVolume(base + delta)
    }

    fun toggleMute() {
        val currentlyMuted = engine.state.value.muted
        if (currentlyMuted) {
            engine.setMute(false)
            if (engine.state.value.volume <= 0.01f) {
                engine.setVolume(volumeBeforeMute.coerceAtLeast(0.5f))
            }
        } else {
            if (engine.state.value.volume > 0f) {
                volumeBeforeMute = engine.state.value.volume
            }
            engine.setMute(true)
        }
    }

    fun setListenMode(enabled: Boolean) {
        engine.setVideoEnabled(!enabled)
        mutableUiState.update {
            it.copy(
                listenMode = enabled,
                activeDanmakuMenu = if (enabled) null else it.activeDanmakuMenu,
                statusBanner = if (enabled) "听视频模式已开启 (vid=no, vo=null)" else "已恢复视频画面",
            )
        }
    }

    fun setAnime4KPreset(preset: Anime4KPresetMode) {
        if (preset == Anime4KPresetMode.OFF) {
            anime4KController.clear()
            mutableUiState.update {
                it.copy(
                    anime4KPreset = Anime4KPresetMode.OFF,
                    statusBanner = "Anime4K 已关闭 (glsl-shaders-clr)",
                )
            }
            return
        }
        val shaderPaths = Anime4KShaderLocator.resolveShaderPaths(
            preset = preset,
            overrideDir = anime4KOverrideDir,
            cacheDir = storageConfig.cacheDir,
        )
        anime4KController.applyShaders(shaderPaths)
        mutableUiState.update {
            it.copy(
                anime4KPreset = preset,
                statusBanner = "Anime4K 已切换: ${preset.name} (${shaderPaths.size} shaders)",
            )
        }
    }

    fun loadDanmakuXml(rawBytes: ByteArray): Int {
        val parsed = DanmakuParser.parse(rawBytes)
        loadDanmakuItems(parsed.standardList)
        return parsed.standardList.size
    }

    fun loadDanmakuProtobuf(segments: List<ByteArray>): Int {
        val parsed = DanmakuParser.parseProtobuf(segments)
        loadDanmakuItems(parsed.standardList)
        return parsed.standardList.size
    }

    fun loadDanmakuItems(items: List<DanmakuItem>) {
        loadedDanmakuItems = items.toList()
        danmakuEngine.replaceWindow(
            window = DanmakuWindow(
                anchorSegment = 1,
                segmentIndices = listOf(1),
                items = loadedDanmakuItems,
            ),
            currentPositionMs = engine.state.value.positionMs,
        )
        mutableUiState.update {
            it.copy(
                danmakuCount = loadedDanmakuItems.size,
                activeDanmakuMenu = null,
            )
        }
    }

    fun sendLocalDanmaku(
        text: String,
        color: Int = 0xFFFFFF,
        layerType: Int = DANMAKU_LAYER_SCROLL,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val item = DanmakuItem().apply {
            danmakuId = localDanmakuIdCounter.getAndDecrement()
            this.text = trimmed
            this.showAtTime = engine.state.value.positionMs.coerceAtLeast(0L)
            this.layerType = layerType
            this.textColor = color
            this.isSelf = true
        }
        loadedDanmakuItems = loadedDanmakuItems + item
        danmakuEngine.addImmediate(item)
        mutableUiState.update { it.copy(danmakuCount = loadedDanmakuItems.size) }
    }

    fun setDanmakuVisible(visible: Boolean) {
        synchronized(danmakuStyleLock) {
            mutableUiState.update {
                it.copy(
                    danmakuVisible = visible,
                    activeDanmakuMenu = if (!visible) null else it.activeDanmakuMenu,
                    statusBanner = if (visible) "弹幕已开启" else "弹幕已隐藏",
                )
            }
            applyEffectiveDanmakuStyle()
        }
    }

    fun updateDanmakuStyle(transform: (DanmakuStyleConfig) -> DanmakuStyleConfig) {
        synchronized(danmakuStyleLock) {
            val updated = transform(userDanmakuStyle)
            userDanmakuStyle = updated.copy(opacity = normalizeDanmakuOpacity(updated.opacity))
            mutableUiState.update { it.copy(danmakuStyle = userDanmakuStyle) }
            applyEffectiveDanmakuStyle()
        }
    }

    fun setDanmakuOpacity(opacity: Float) {
        updateDanmakuStyle { it.copy(opacity = normalizeDanmakuOpacity(opacity)) }
    }

    fun hitTestDanmaku(
        canvasX: Float,
        canvasY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        positionMsOverride: Long? = null,
    ): DesktopDanmakuHitResult? {
        val current = mutableUiState.value
        if (!current.danmakuVisible || current.listenMode) return null
        val (normX, normY) = projectCanvasToNormalizedVideo(
            canvasX = canvasX,
            canvasY = canvasY,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            videoWidth = current.engineState.decoderStats.width,
            videoHeight = current.engineState.decoderStats.height,
        ) ?: return null
        val posMs = positionMsOverride ?: current.engineState.positionMs
        val hit = danmakuEngine.hitTestNormalized(normX, normY, posMs).firstOrNull() ?: return null
        return DesktopDanmakuHitResult(
            item = hit,
            normalizedX = normX,
            normalizedY = normY,
            positionMs = posMs,
        )
    }

    fun openDanmakuActionMenu(
        canvasX: Float,
        canvasY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        screenX: Int,
        screenY: Int,
    ): DesktopDanmakuMenuState? {
        val hit = hitTestDanmaku(canvasX, canvasY, canvasWidth, canvasHeight) ?: run {
            dismissDanmakuMenu()
            return null
        }
        val menu = DesktopDanmakuMenuState(
            item = hit.item,
            screenX = screenX,
            screenY = screenY,
            liked = hit.item.danmakuId in mutableUiState.value.likedDanmakuIds,
        )
        mutableUiState.update { it.copy(activeDanmakuMenu = menu) }
        return menu
    }

    fun dismissDanmakuMenu() {
        mutableUiState.update { it.copy(activeDanmakuMenu = null) }
    }

    fun likeDanmaku(item: DanmakuItem) {
        val id = item.danmakuId
        if (id != 0L) {
            item.likeCount += 1L
        }
        mutableUiState.update { current ->
            val updatedLikes = if (id != 0L) current.likedDanmakuIds + id else current.likedDanmakuIds
            current.copy(
                likedDanmakuIds = updatedLikes,
                activeDanmakuMenu = current.activeDanmakuMenu?.let { menu ->
                    if (menu.item.danmakuId == id) menu.copy(liked = true) else menu
                },
                statusBanner = "已点赞弹幕: ${cleanDanmakuText(item)}",
            )
        }
        hooks.onLikeDanmaku(item)
    }

    fun copyDanmakuText(item: DanmakuItem): String {
        val text = cleanDanmakuText(item)
        hooks.onCopyDanmaku(item, text)
        mutableUiState.update {
            it.copy(
                activeDanmakuMenu = null,
                statusBanner = "已复制弹幕: $text",
            )
        }
        return text
    }

    fun blockDanmaku(item: DanmakuItem) {
        val userHash = item.userHash.trim()
        synchronized(danmakuStyleLock) {
            val updatedBlockedHashes = if (userHash.isNotEmpty()) {
                userDanmakuStyle.blockedUserHashes + userHash
            } else {
                userDanmakuStyle.blockedUserHashes
            }
            val updatedHiddenIds = if (item.danmakuId != 0L) {
                userDanmakuStyle.hiddenIds + item.danmakuId
            } else {
                userDanmakuStyle.hiddenIds
            }
            val updatedHiddenTexts = if (userHash.isEmpty() && item.danmakuId == 0L) {
                userDanmakuStyle.hiddenTexts + cleanDanmakuText(item)
            } else {
                userDanmakuStyle.hiddenTexts
            }
            userDanmakuStyle = userDanmakuStyle.copy(
                blockedUserHashes = updatedBlockedHashes,
                hiddenIds = updatedHiddenIds,
                hiddenTexts = updatedHiddenTexts,
            )
            mutableUiState.update {
                it.copy(
                    danmakuStyle = userDanmakuStyle,
                    blockedUserHashes = updatedBlockedHashes,
                    activeDanmakuMenu = null,
                    statusBanner = if (userHash.isNotEmpty()) "已屏蔽弹幕发送者 ($userHash)" else "已屏蔽该条弹幕",
                )
            }
            applyEffectiveDanmakuStyle()
        }
        hooks.onBlockDanmaku(item)
    }

    fun recallDanmaku(item: DanmakuItem) {
        synchronized(danmakuStyleLock) {
            val updatedHiddenIds = if (item.danmakuId != 0L) {
                userDanmakuStyle.hiddenIds + item.danmakuId
            } else {
                userDanmakuStyle.hiddenIds
            }
            val updatedHiddenTexts = if (item.danmakuId == 0L) {
                userDanmakuStyle.hiddenTexts + cleanDanmakuText(item)
            } else {
                userDanmakuStyle.hiddenTexts
            }
            userDanmakuStyle = userDanmakuStyle.copy(
                hiddenIds = updatedHiddenIds,
                hiddenTexts = updatedHiddenTexts,
            )
            mutableUiState.update { current ->
                current.copy(
                    danmakuStyle = userDanmakuStyle,
                    recalledDanmakuIds = if (item.danmakuId != 0L) {
                        current.recalledDanmakuIds + item.danmakuId
                    } else {
                        current.recalledDanmakuIds
                    },
                    activeDanmakuMenu = null,
                    statusBanner = "已撤回弹幕: ${cleanDanmakuText(item)}",
                )
            }
            applyEffectiveDanmakuStyle()
        }
        hooks.onRecallDanmaku(item)
    }

    fun importExternalSubtitle(fileName: String, rawBytes: ByteArray): List<SubtitleCue> {
        val decoded = decodeSubtitleDocument(rawBytes)
        val cues = DesktopSubtitleCodec.parse(fileName, decoded)
        activeRawSubtitleText = decoded
        val playableFile = DesktopSubtitleCodec.writeMpvPlayableFile(
            fileName = fileName,
            cues = cues,
            cacheDir = storageConfig.cacheDir.resolve("subtitles"),
            rawSource = decoded,
        )
        engine.addExternalSubtitle(playableFile.toString())
        mutableUiState.update {
            it.copy(
                subtitleCues = cues,
                subtitleTrackName = fileName,
                statusBanner = "已加载外挂字幕: $fileName (${cues.size} 条)",
            )
        }
        return cues
    }

    fun exportExternalSubtitle(format: SubtitleDocumentFormat): String {
        val cues = mutableUiState.value.subtitleCues
        require(cues.isNotEmpty()) { "当前没有可导出的外挂字幕" }
        return DesktopSubtitleCodec.encode(cues, format)
    }

    fun setSubtitleVisible(visible: Boolean) {
        engine.setExternalSubtitleVisible(visible)
    }

    fun setSubtitleOffsetMs(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-60_000L, 60_000L)
        mutableUiState.update { it.copy(subtitleOffsetMs = clamped) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        mutableUiState.update { it.copy(isFullscreen = fullscreen) }
        hooks.onToggleFullscreen(fullscreen)
    }

    fun handleShortcutAction(action: DesktopPlayerShortcutAction): Boolean {
        when (action) {
            DesktopPlayerShortcutAction.TogglePlayPause -> togglePlayPause()
            is DesktopPlayerShortcutAction.SeekRelative -> seekRelative(action.deltaMs)
            is DesktopPlayerShortcutAction.SeekPercent -> {
                val duration = engine.state.value.durationMs
                if (duration > 0L) {
                    seekTo((duration * action.fraction).toLong())
                }
            }
            is DesktopPlayerShortcutAction.SetLongPressBoost -> {
                if (action.active && !mutableUiState.value.longPressBoostActive) {
                    speedBeforeBoost = engine.state.value.speed
                    mutableUiState.update { it.copy(longPressBoostActive = true) }
                    engine.setSpeed(2.0f)
                } else if (!action.active && mutableUiState.value.longPressBoostActive) {
                    mutableUiState.update { it.copy(longPressBoostActive = false) }
                    engine.setSpeed(speedBeforeBoost)
                }
            }
            is DesktopPlayerShortcutAction.AdjustVolume -> adjustVolume(action.delta)
            DesktopPlayerShortcutAction.ToggleFullscreen -> setFullscreen(!mutableUiState.value.isFullscreen)
            DesktopPlayerShortcutAction.ToggleDanmaku -> setDanmakuVisible(!mutableUiState.value.danmakuVisible)
            DesktopPlayerShortcutAction.ToggleMute -> toggleMute()
            DesktopPlayerShortcutAction.DismissPopupOrExitFullscreen -> {
                val current = mutableUiState.value
                when {
                    current.activeDanmakuMenu != null -> dismissDanmakuMenu()
                    current.isFullscreen -> setFullscreen(false)
                    else -> return false
                }
            }
        }
        return true
    }

    fun saveCurrentProgress() {
        val current = mutableUiState.value
        if (current.bvid.isBlank()) return
        progressManager.savePosition(
            bvid = current.bvid,
            cid = current.cid,
            positionMs = current.engineState.positionMs,
            durationMs = current.engineState.durationMs,
        )
    }

    override fun close() {
        if (closed) return
        closed = true
        saveCurrentProgress()
        scope.cancel()
        runCatching { systemMediaBridge.close() }
        danmakuEngine.close()
        engine.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeSettingsFlows(resolvedContext: PlatformContext) {
        scope.launch {
            SettingsManager.getHwDecode(resolvedContext)
                .distinctUntilChanged()
                .collect { enabled ->
                    if (!closed) {
                        engine.setHardwareDecodeEnabled(enabled)
                    }
                }
        }
        scope.launch {
            SettingsManager.getDefaultPlaybackSpeed(resolvedContext)
                .distinctUntilChanged()
                .collect { speed ->
                    if (!closed) {
                        setSpeed(speed)
                    }
                }
        }
        scope.launch {
            SettingsManager.getDanmakuSettings(resolvedContext)
                .distinctUntilChanged()
                .collect { settings ->
                    if (closed) return@collect
                    synchronized(danmakuStyleLock) {
                        if (closed) return@synchronized
                        val updatedStyle = userDanmakuStyle.copy(
                            opacity = normalizeDanmakuOpacity(settings.opacity),
                            fontScale = settings.fontScale,
                            scrollDurationMs = resolveDanmakuScrollDurationMillis(
                                scrollDurationSeconds = settings.scrollDurationSeconds,
                                speedFactor = settings.speed,
                                scrollFixedVelocity = settings.scrollFixedVelocity,
                                viewportWidthPx = userDanmakuStyle.resolutionWidth,
                            ),
                            pinnedDurationMs = resolveDanmakuPinnedDurationMillis(settings.staticDurationSeconds),
                            displayAreaRatio = settings.displayArea,
                            strokeWidth = settings.strokeWidth,
                            bold = settings.fontWeight >= 7,
                            lineHeightMultiplier = settings.lineHeight,
                            massiveMode = settings.massiveMode,
                            blockTypes = userDanmakuStyle.blockTypes.copy(
                                allowScroll = settings.allowScroll,
                                allowTop = settings.allowTop,
                                allowBottom = settings.allowBottom,
                                allowColorful = settings.allowColorful,
                                allowSpecial = settings.allowSpecial,
                            ),
                        )
                        userDanmakuStyle = updatedStyle
                        mutableUiState.update {
                            it.copy(
                                danmakuVisible = settings.enabled,
                                danmakuStyle = updatedStyle,
                            )
                        }
                        applyEffectiveDanmakuStyle()
                    }
                }
        }
        scope.launch {
            PluginManager.pluginsFlow
                .map { infos ->
                    infos.firstOrNull {
                        it.plugin is Anime4KPlugin || it.plugin.id == "anime4k"
                    }
                }
                .flatMapLatest { info ->
                    val enhancementPlugin = info?.plugin as? VideoEnhancementPluginApi
                    if (info == null || !info.enabled || enhancementPlugin == null) {
                        flowOf(Anime4KPresetMode.OFF)
                    } else {
                        enhancementPlugin.configState.map { config ->
                            when (config.preset) {
                                Anime4KPreset.FAST -> Anime4KPresetMode.EFFICIENCY
                                Anime4KPreset.QUALITY -> Anime4KPresetMode.QUALITY
                            }
                        }
                    }
                }
                .distinctUntilChanged()
                .collect { preset ->
                    if (!closed && mutableUiState.value.anime4KPreset != preset) {
                        setAnime4KPreset(preset)
                    }
                }
        }
    }

    private fun applyEffectiveDanmakuStyle() {
        val visible = mutableUiState.value.danmakuVisible
        val effective = if (visible) {
            userDanmakuStyle
        } else {
            userDanmakuStyle.copy(
                blockTypes = DanmakuBlockTypes(
                    allowScroll = false,
                    allowTop = false,
                    allowBottom = false,
                    allowReverse = false,
                    allowColorful = false,
                    allowSpecial = false,
                )
            )
        }
        danmakuEngine.updateStyleConfig(effective)
    }

    private fun syncDanmakuTrackToEngine(assPath: Path, @Suppress("UNUSED_PARAMETER") doc: AssDanmakuDocument) {
        val pathString = assPath.toAbsolutePath().normalize().toString()
        val state = engine.state.value
        val alreadyAttachedSamePath = state.danmakuAssTrackPath == pathString
        val hasActivePlayback = state.status != PlayerEngineStatus.IDLE &&
            state.status != PlayerEngineStatus.RELEASED
        if (alreadyAttachedSamePath && hasActivePlayback) {
            engine.reloadDanmakuAssTrack()
        } else {
            engine.setDanmakuAssTrack(pathString)
        }
    }

    private fun cleanDanmakuText(item: DanmakuItem): String =
        item.mergedOriginalText?.takeIf { it.isNotBlank() } ?: item.text.orEmpty()

    companion object {
        const val PODCAST_SEEK_STEP_MS: Long = 15_000L

        /** Projects canvas pixel coordinates onto normalized `[0f, 1f]` video coordinates accounting for letterbox/pillarbox. */
        fun projectCanvasToNormalizedVideo(
            canvasX: Float,
            canvasY: Float,
            canvasWidth: Float,
            canvasHeight: Float,
            videoWidth: Int,
            videoHeight: Int,
        ): Pair<Float, Float>? {
            if (canvasWidth <= 0f || canvasHeight <= 0f) return null
            val videoAspect = if (videoWidth > 0 && videoHeight > 0) {
                videoWidth.toFloat() / videoHeight.toFloat()
            } else {
                16f / 9f
            }
            val canvasAspect = canvasWidth / canvasHeight
            val rectW: Float
            val rectH: Float
            val rectX: Float
            val rectY: Float
            if (canvasAspect > videoAspect) {
                rectH = canvasHeight
                rectW = rectH * videoAspect
                rectX = (canvasWidth - rectW) * 0.5f
                rectY = 0f
            } else {
                rectW = canvasWidth
                rectH = rectW / videoAspect
                rectX = 0f
                rectY = (canvasHeight - rectH) * 0.5f
            }
            if (rectW <= 0f || rectH <= 0f) return null
            val normX = (canvasX - rectX) / rectW
            val normY = (canvasY - rectY) / rectH
            if (normX !in 0f..1f || normY !in 0f..1f) return null
            return normX to normY
        }

        fun createDefault(
            headless: Boolean = false,
            storageConfig: PortableStorageConfig = PortableDataPaths.resolve(),
            nativeDirOverride: String? = null,
            anime4KOverrideDir: String? = null,
            hooks: DesktopPlaybackHooks = DesktopPlaybackHooks(),
            systemMediaBridge: SystemMediaBridge = com.android.purebilibili.desktop.media.DesktopSmtcBridge.createOrFallback(headless = headless),
            appContext: PlatformContext? = null,
            observePlatformSettings: Boolean = !headless,
        ): DesktopPlayerSessionController {
            val engine = MpvPlayerEngine(
                initialWindowHandle = 0L,
                headless = headless,
                nativeDirOverride = nativeDirOverride,
            )
            return DesktopPlayerSessionController(
                engine = engine,
                storageConfig = storageConfig,
                anime4KOverrideDir = anime4KOverrideDir,
                hooks = hooks,
                systemMediaBridge = systemMediaBridge,
                observePlatformSettings = observePlatformSettings,
                appContext = appContext,
            )
        }

        private fun collectAllDashAudioTracks(playUrlData: PlayUrlData): List<DashAudio> {
            val dash = playUrlData.dash ?: return emptyList()
            val list = ArrayList<DashAudio>()
            list.addAll(dash.audio.orEmpty())
            dash.dolby?.audio?.let { list.addAll(it) }
            dash.flac?.audio?.let { list.add(it) }
            return list.filter { it.id > 0 && it.getValidUrl().isNotBlank() }
                .distinctBy { it.id }
                .sortedByDescending { it.bandwidth }
        }

        private fun resolveAudioTrackLabel(track: DashAudio): String = when (track.id) {
            30251 -> "Hi-Res 无损"
            30250 -> "杜比全景声"
            30280 -> "高码率 192K"
            30232 -> "中码率 132K"
            30216 -> "标准 64K"
            else -> "音轨 ${track.id} (${track.codecs.ifBlank { "mp4a" }})"
        }

        private fun buildCdnOptions(video: DashVideo?, audio: DashAudio?): List<DesktopCdnOption> {
            if (video == null) return emptyList()
            val videoUrls = (listOf(video.baseUrl) + video.backupUrl.orEmpty()).filter { it.isNotBlank() }.distinct()
            val audioUrls = if (audio != null) {
                (listOf(audio.baseUrl) + audio.backupUrl.orEmpty()).filter { it.isNotBlank() }.distinct()
            } else {
                emptyList()
            }
            return buildCdnOptionsFromUrls(videoUrls, audioUrls)
        }

        private fun buildCdnOptionsFromUrls(
            videoUrls: List<String>,
            audioUrls: List<String>,
        ): List<DesktopCdnOption> {
            return videoUrls.mapIndexed { idx, vUrl ->
                val host = runCatching { URI(vUrl).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: "line-${idx + 1}"
                val matchedAudio = audioUrls.getOrNull(idx) ?: audioUrls.firstOrNull()
                DesktopCdnOption(
                    index = idx,
                    host = host,
                    displayName = if (idx == 0) "主线路 ($host)" else "备用 $idx ($host)",
                    videoUrl = vUrl,
                    audioUrl = matchedAudio,
                )
            }
        }
    }
}
