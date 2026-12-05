package com.android.purebilibili.feature.video.usecase

import com.android.purebilibili.core.cooldown.CooldownStatus
import com.android.purebilibili.core.cooldown.PlaybackCooldownManager
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.core.player.dash.buildLocalDashManifest
import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.core.player.resolvePlaybackCompletionPositionMs
import com.android.purebilibili.core.store.PlayerSettingsCache
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.MediaUtils
import com.android.purebilibili.core.util.VideoTrackCapabilities
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.AiAudioInfo
import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.PlayerInfoData
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.SegmentBase
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.getBestVideo
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.HistoryRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.advertisedVideoQualityIds
import com.android.purebilibili.data.repository.playableVideoQualityIds
import com.android.purebilibili.data.repository.shouldFetchCommentEmoteMapOnVideoLoad
import com.android.purebilibili.data.repository.shouldRefreshVipStatusOnVideoLoad
import com.android.purebilibili.data.repository.vipVideoQualityIds
import com.android.purebilibili.feature.video.controller.QualityManager
import com.android.purebilibili.feature.video.playback.audio.AudioFallbackReason
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.collectAudioStreamCandidates
import com.android.purebilibili.feature.video.playback.audio.resolveAudioStreamSelection
import com.android.purebilibili.feature.video.playback.policy.buildAdaptiveDashTrackSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

private const val PLAYER_STATE_IDLE = 1
private const val PLAYER_STATE_BUFFERING = 2

sealed class VideoLoadResult {
    data class Success(
        val info: ViewInfo,
        val playUrl: String,
        val audioUrl: String?,
        val related: List<RelatedVideo>,
        val quality: Int,
        val resolvedTargetQuality: Int = quality,
        val qualityIds: List<Int>,
        val qualityLabels: List<String>,
        val switchableQualityIds: List<Int> = emptyList(),
        val cachedDashVideos: List<DashVideo>,
        val cachedDashAudios: List<DashAudio>,
        val cachedDash: Dash? = null,
        val requestedAudioQuality: Int = -1,
        val selectedAudioQuality: Int = -1,
        val availableAudioQualities: List<AudioQualityOption> = emptyList(),
        val audioFallbackReason: AudioFallbackReason? = null,
        val emoteMap: Map<String, String>,
        val isLoggedIn: Boolean,
        val isVip: Boolean,
        val isFollowing: Boolean,
        val isFavorited: Boolean,
        val isLiked: Boolean,
        val coinCount: Int,
        val likeStatusKnown: Boolean = false,
        val followStatusKnown: Boolean = false,
        val duration: Long = 0,
        val videoCodecId: Int = 0,
        val audioCodecId: Int = 0,
        val aiAudio: AiAudioInfo? = null,
        val curAudioLang: String? = null,
        val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
        val lastPlayCid: Long = 0,
        val serverPositionMs: Long? = null,
        val vipQualityIds: Set<Int> = emptySet(),
    ) : VideoLoadResult()

    data class Error(
        val error: VideoLoadError,
        val canRetry: Boolean = true,
    ) : VideoLoadResult()
}

fun resolveVideoLoadDurationMs(
    playUrlDurationMs: Long,
    info: ViewInfo,
): Long {
    val safePlayUrlDurationMs = playUrlDurationMs.coerceAtLeast(0L)
    if (safePlayUrlDurationMs > 0L) return safePlayUrlDurationMs

    val pageDurationSeconds = info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0L
    return pageDurationSeconds.coerceAtLeast(0L) * 1000L
}

/** 已到看完位置的缓存从 0 开始，否则沿用缓存位置。 */
fun resolveRestoredPlaybackPositionMs(
    cachedPositionMs: Long,
    videoDurationMs: Long,
): Long {
    if (cachedPositionMs <= 0L) return 0L
    if (videoDurationMs > 0L && cachedPositionMs >= resolvePlaybackCompletionPositionMs(videoDurationMs)) return 0L
    return cachedPositionMs
}

data class QualitySwitchResult(
    val videoUrl: String,
    val audioUrl: String?,
    val actualQuality: Int,
    val wasFallback: Boolean,
    val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
    val cachedDashVideos: List<DashVideo>,
    val cachedDashAudios: List<DashAudio>,
    val cachedDash: Dash? = null,
    val requestedAudioQuality: Int = -1,
    val selectedAudioQuality: Int = -1,
    val availableAudioQualities: List<AudioQualityOption> = emptyList(),
    val audioFallbackReason: AudioFallbackReason? = null,
    val switchableQualityIds: List<Int> = emptyList(),
    val qualityIds: List<Int> = emptyList(),
    val qualityLabels: List<String> = emptyList(),
    val vipQualityIds: Set<Int> = emptySet(),
)

data class PlaybackSelectionResult(
    val videoUrl: String,
    val audioUrl: String?,
    val actualQuality: Int,
    val isDashPlayback: Boolean,
    val adaptiveDashSource: AdaptiveDashPlaybackSource? = null,
    val cachedDashVideos: List<DashVideo>,
    val cachedDashAudios: List<DashAudio>,
    val cachedDash: Dash? = null,
    val requestedAudioQuality: Int = -1,
    val selectedAudioQuality: Int = -1,
    val availableAudioQualities: List<AudioQualityOption> = emptyList(),
    val audioFallbackReason: AudioFallbackReason? = null,
    val switchableQualityIds: List<Int>,
    val qualityIds: List<Int>,
    val qualityLabels: List<String>,
    val videoCodec: String? = null,
    val videoBandwidth: Int? = null,
    val audioBandwidth: Int? = null,
    val vipQualityIds: Set<Int> = emptySet(),
)

fun shouldPreparePlayerOnLoad(playWhenReady: Boolean): Boolean = true

enum class PlaybackBootstrapMode {
    DETAIL_ONLY,
    DETAIL_AND_PLAYURL_PARALLEL,
}

fun resolvePlaybackBootstrapMode(
    bvid: String,
    cid: Long,
): PlaybackBootstrapMode {
    return if (bvid.trim().startsWith("BV", ignoreCase = true) && cid > 0L) {
        PlaybackBootstrapMode.DETAIL_AND_PLAYURL_PARALLEL
    } else {
        PlaybackBootstrapMode.DETAIL_ONLY
    }
}

fun resolvePlaybackBootstrapCid(requestCid: Long, cachedCid: Long): Long =
    requestCid.takeIf { it > 0L } ?: cachedCid.coerceAtLeast(0L)

fun shouldFetchRelatedVideosAfterVideoDetail(bvid: String): Boolean {
    val normalized = bvid.trim()
    return normalized.isBlank() || normalized.startsWith("av", ignoreCase = true)
}

fun resolveRelatedVideosRequestBvid(
    requestBvid: String,
    canonicalBvid: String,
): String {
    val normalizedRequest = requestBvid.trim()
    val normalizedCanonical = canonicalBvid.trim()
    if (normalizedRequest.startsWith("BV", ignoreCase = true)) return normalizedRequest
    return normalizedCanonical.takeIf { it.startsWith("BV", ignoreCase = true) }.orEmpty()
}

fun shouldUseAdaptiveDashPlayback(
    adaptiveDashSource: AdaptiveDashPlaybackSource?,
    audioUrl: String?,
    dashSegmentRequestsEnabled: Boolean = true,
): Boolean {
    val source = adaptiveDashSource ?: return false
    if (!dashSegmentRequestsEnabled) return false
    if (source.videoTracks.isEmpty()) return false
    if (!audioUrl.isNullOrBlank() && source.audioTracks.isEmpty()) return false

    return source.videoTracks.all { it.segmentBase.hasCompleteDashByteRanges() } &&
        source.audioTracks.all { it.segmentBase.hasCompleteDashByteRanges() }
}

private fun SegmentBase?.hasCompleteDashByteRanges(): Boolean {
    return this?.initialization?.isNotBlank() == true &&
        this.indexRange?.isNotBlank() == true
}

fun shouldPreparePlayerBeforeExplicitPlay(
    playbackState: Int,
    hasMediaItems: Boolean,
): Boolean = hasMediaItems && playbackState == PLAYER_STATE_IDLE

fun shouldPauseForPlaybackToggle(
    isPlaying: Boolean,
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean = playWhenReady && (isPlaying || playbackState == PLAYER_STATE_BUFFERING)

internal interface PlatformPlaybackPlayerAdapter {
    fun getCurrentPosition(): Long
    fun getDuration(): Long
    fun seekTo(positionMs: Long, resumePlayback: Boolean)
    fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        seekTo: Long,
        playWhenReady: Boolean,
        cdnCacheKeysByUrl: Map<String, String>,
        dashSegmentRequestsEnabled: Boolean,
    )
    fun playVideo(url: String, seekTo: Long, playWhenReady: Boolean)
}

class VideoPlaybackUseCase(
    private var progressManager: PlaybackProgressManager = PlaybackProgressManager(),
    private val qualityManager: QualityManager = QualityManager(),
    private val videoTrackFilter: (List<DashVideo>) -> List<DashVideo> = { tracks ->
        val ctx = NetworkModule.appContext ?: AppRuntimeContext.getOrNull()
        if (ctx != null) VideoTrackCapabilities.filterForPlayback(ctx, tracks) else tracks
    },
) {
    companion object {
        private const val TAG = "VideoPlaybackUseCase"
        private const val API_ONLY_VISIBLE_QUALITY_FLOOR = 80
        private const val PREMIUM_API_ONLY_QUALITY_FLOOR = 112
    }

    data class QualityMergeResult(
        val switchableQualities: List<Int>,
        val apiOnlyHighQualities: List<Int>,
        val mergedQualityIds: List<Int>,
    )

    data class QualitySelectionState(
        val qualityIds: List<Int>,
        val qualityLabels: List<String>,
        val switchableQualityIds: List<Int>,
    )

    internal var platformAdapter: PlatformPlaybackPlayerAdapter? = null
    internal var playerEngine: BiliPlayerEngine? = null
    internal var appContext: PlatformContext? = null

    fun initWithContext(context: PlatformContext) {
        appContext = context
        progressManager = PlaybackProgressManager.getInstance(context)
    }

    fun attachEngine(engine: BiliPlayerEngine) {
        playerEngine = engine
    }

    private suspend fun loadPlaybackHistory(info: ViewInfo): PlayerInfoData? =
        HistoryRepository
            .getPlaybackHistory(info.bvid, info.cid)
            .onFailure { PlatformLog.w(TAG, "播放历史读取失败", it) }
            .getOrNull()

    suspend fun loadVideo(
        bvid: String,
        aid: Long = 0,
        cid: Long = 0L,
        defaultQuality: Int = 64,
        audioQualityPreference: Int = -1,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        audioLang: String? = null,
        playWhenReady: Boolean = true,
        isAv1SupportedOverride: Boolean? = null,
        isHdrSupportedOverride: Boolean? = null,
        isDolbyVisionSupportedOverride: Boolean? = null,
        onProgress: (String) -> Unit = {},
        onVideoInfo: (ViewInfo) -> Unit = {},
        videoInfoLoader: (suspend () -> Result<ViewInfo>)? = null,
        onPlaybackDataReady: suspend (Long, PlayUrlData) -> Unit = { _, _ -> },
        playbackSpeedOverride: Float? = null,
        onDataLoadStage: (PlaybackDataLoadStage) -> Unit = {},
    ): VideoLoadResult {
        try {
            val videoIdentifier = bvid.ifEmpty { "aid:$aid" }
            when (val cooldownStatus = PlaybackCooldownManager.getCooldownStatus(videoIdentifier)) {
                is CooldownStatus.GlobalCooldown -> {
                    PlatformLog.w(TAG, "⏳ 全局冷却中，跳过请求: ${cooldownStatus.remainingMinutes}分${cooldownStatus.remainingSeconds}秒")
                    return VideoLoadResult.Error(
                        error = VideoLoadError.GlobalCooldown(
                            cooldownStatus.remainingMs,
                            PlaybackCooldownManager.getConsecutiveFailures(),
                        ),
                        canRetry = false,
                    )
                }
                is CooldownStatus.VideoCooldown -> {
                    PlatformLog.w(TAG, "⏳ 视频冷却中: $videoIdentifier，剩余 ${cooldownStatus.remainingMinutes}分${cooldownStatus.remainingSeconds}秒")
                    return VideoLoadResult.Error(
                        error = VideoLoadError.RateLimited(cooldownStatus.remainingMs, videoIdentifier),
                        canRetry = false,
                    )
                }
                is CooldownStatus.Ready -> Unit
            }

            onProgress("Loading video info...")

            val (detailResult, relatedVideos, emoteMap) = coroutineScope {
                val bootstrapCid = resolvePlaybackBootstrapCid(
                    requestCid = cid,
                    cachedCid = VideoRepository.cachedVideoCid(bvid, aid),
                )
                val bootstrapMode = resolvePlaybackBootstrapMode(
                    bvid = bvid,
                    cid = bootstrapCid,
                )
                val emoteMap = if (shouldFetchCommentEmoteMapOnVideoLoad()) {
                    CommentRepository.getEmoteMap()
                } else {
                    emptyMap()
                }

                val mergedDetailResult = when (bootstrapMode) {
                    PlaybackBootstrapMode.DETAIL_AND_PLAYURL_PARALLEL -> {
                        val infoDeferred = async {
                            videoInfoLoader?.invoke() ?: VideoRepository.getVideoInfoOnly(
                                bvid = bvid,
                                aid = aid,
                                requestedCid = cid,
                            )
                        }
                        val playUrlDeferred = async {
                            VideoRepository.getInitialPlayUrlData(
                                bvid = bvid,
                                cid = bootstrapCid,
                                targetQuality = defaultQuality,
                                audioLang = audioLang,
                            )
                        }

                        infoDeferred.await().fold(
                            onSuccess = { info ->
                                onVideoInfo(info)
                                loadConfirmedPlaybackData(
                                    info = info,
                                    loadPlayData = {
                                        if (info.cid == bootstrapCid) {
                                            playUrlDeferred.await()
                                        } else {
                                            playUrlDeferred.cancel()
                                            VideoRepository.getInitialPlayUrlData(
                                                bvid = info.bvid,
                                                cid = info.cid,
                                                targetQuality = defaultQuality,
                                                audioLang = audioLang,
                                            )
                                        }
                                    },
                                    loadHistory = ::loadPlaybackHistory,
                                    onStage = onDataLoadStage,
                                    onPlaybackDataReady = onPlaybackDataReady,
                                )
                            },
                            onFailure = { error ->
                                playUrlDeferred.cancel()
                                Result.failure(error)
                            },
                        )
                    }

                    PlaybackBootstrapMode.DETAIL_ONLY -> {
                        (videoInfoLoader?.invoke() ?: VideoRepository.getVideoInfoOnly(
                            bvid = bvid,
                            aid = aid,
                            requestedCid = cid,
                        )).fold(
                            onSuccess = { info ->
                                onVideoInfo(info)
                                loadConfirmedPlaybackData(
                                    info = info,
                                    loadPlayData = {
                                        VideoRepository.getInitialPlayUrlData(
                                            bvid = info.bvid,
                                            cid = info.cid,
                                            targetQuality = defaultQuality,
                                            audioLang = audioLang,
                                        )
                                    },
                                    loadHistory = ::loadPlaybackHistory,
                                    onStage = onDataLoadStage,
                                    onPlaybackDataReady = onPlaybackDataReady,
                                )
                            },
                            onFailure = { Result.failure(it) },
                        )
                    }
                }

                Triple(mergedDetailResult, emptyList<RelatedVideo>(), emoteMap)
            }

            return detailResult.fold(
                onSuccess = { (info, playData, history) ->
                    val isLogin = VideoRepository.isPlaybackLoggedIn()
                    var isVip = VideoRepository.isPlaybackVip()
                    if (isLogin && !isVip && shouldRefreshVipStatusOnVideoLoad()) {
                        try {
                            val navResult = VideoRepository.getPlaybackNavInfo()
                            navResult.onSuccess { navData ->
                                isVip = navData.vip.status == 1
                                if (!VideoRepository.isUsingDedicatedPlaybackAccount()) {
                                    TokenManager.isVipCache = isVip
                                }
                                PlatformLog.d(TAG, "Refreshed VIP status: $isVip")
                            }
                        } catch (e: Exception) {
                            PlatformLog.d(TAG, "Failed to refresh VIP status: ${e.message}")
                        }
                    }

                    val platformCtx = currentPlatformContext()
                    val isHdrSupported = isHdrSupportedOverride ?: MediaUtils.isHdrSupported(platformCtx)
                    val isDolbyVisionSupported = isDolbyVisionSupportedOverride ?: MediaUtils.isDolbyVisionSupported(platformCtx)
                    val targetQn = if (defaultQuality >= 127) {
                        val maxAccept = resolveAutoHighestTargetQuality(
                            playableQualities = playData.playableVideoQualityIds()
                                .ifEmpty { listOf(playData.quality) },
                            isHdrSupported = isHdrSupported,
                            isDolbyVisionSupported = isDolbyVisionSupported,
                        )
                        PlatformLog.d(
                            TAG,
                            "自动最高画质: accept_quality=${playData.accept_quality}, isLoggedIn=$isLogin, isVip=$isVip, HDR=$isHdrSupported, DV=$isDolbyVisionSupported, 选择 $maxAccept",
                        )
                        maxAccept
                    } else {
                        if (defaultQuality > 0) defaultQuality else playData.quality
                    }

                    val selectionSpeed = playbackSpeedOverride ?: 1.0f
                    val allowPremiumApiOnlyQualities = !VideoRepository.isAppApiCoolingDown()
                    val selection = withContext(Dispatchers.Default) {
                        resolvePlaybackSelection(
                            playUrlData = playData,
                            targetQuality = targetQn,
                            audioQualityPreference = audioQualityPreference,
                            playbackSpeed = selectionSpeed,
                            videoCodecPreference = videoCodecPreference,
                            videoSecondCodecPreference = videoSecondCodecPreference,
                            isHevcSupported = MediaUtils.isHevcSupportedForPlayback(platformCtx),
                            isAv1Supported = isAv1SupportedOverride ?: MediaUtils.isAv1SupportedForPlayback(platformCtx),
                            isDolbyVisionSupported = isDolbyVisionSupported,
                            isDolbyAudioSupported = MediaUtils.isDolbyAtmosAudioSupported(),
                            isDolbyAudioSoftwareDecoded = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
                            allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities,
                            lockSelectedQuality = true,
                        )
                    }

                    if (selection == null) {
                        PlaybackCooldownManager.recordFailure(bvid, "播放地址为空")
                        return@fold VideoLoadResult.Error(
                            error = VideoLoadError.PlayUrlEmpty,
                            canRetry = true,
                        )
                    }

                    PlaybackCooldownManager.recordSuccess(bvid)

                    val apiQualities = playData.advertisedVideoQualityIds()
                    val dashVideoIds = playData.playableVideoQualityIds()

                    val qualityMergeResult = mergeQualityOptions(
                        apiQualities = apiQualities,
                        dashVideoIds = dashVideoIds,
                        allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities,
                    )
                    val qualitySelectionState = buildQualitySelectionState(
                        apiQualities = apiQualities,
                        dashVideoIds = dashVideoIds,
                        allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities,
                    )

                    PlatformLog.d(
                        TAG,
                        "Quality merge: api=$apiQualities, dash=$dashVideoIds, switchable=${qualityMergeResult.switchableQualities}, apiOnlyHigh=${qualityMergeResult.apiOnlyHighQualities}, merged=${qualitySelectionState.qualityIds}",
                    )
                    PlatformLog.d(
                        TAG,
                        buildPlaybackSelectionSummary(
                            bvid = info.bvid.ifBlank { bvid },
                            cid = info.cid,
                            defaultQuality = defaultQuality,
                            targetQuality = targetQn,
                            returnedQuality = playData.quality,
                            selectedDashQuality = selection.actualQuality.takeIf { selection.isDashPlayback },
                            selectedDashCodec = selection.videoCodec,
                            selectedDashBandwidth = selection.videoBandwidth,
                            selectedAudioBandwidth = selection.audioBandwidth,
                            mergedQualityIds = qualitySelectionState.qualityIds,
                            isLoggedIn = isLogin,
                            isVip = isVip,
                        ),
                    )

                    val cachedFollow = if (isLogin) ActionRepository.cachedFollowStatus(info.owner.mid) else false
                    val cachedLike = if (isLogin) ActionRepository.cachedLikeStatus(info.aid) else false

                    VideoLoadResult.Success(
                        info = info,
                        playUrl = selection.videoUrl,
                        audioUrl = selection.audioUrl,
                        related = relatedVideos,
                        quality = selection.actualQuality,
                        resolvedTargetQuality = targetQn,
                        qualityIds = selection.qualityIds,
                        qualityLabels = selection.qualityLabels,
                        vipQualityIds = selection.vipQualityIds,
                        switchableQualityIds = selection.switchableQualityIds,
                        cachedDashVideos = selection.cachedDashVideos,
                        cachedDashAudios = selection.cachedDashAudios,
                        cachedDash = selection.cachedDash,
                        requestedAudioQuality = selection.requestedAudioQuality,
                        selectedAudioQuality = selection.selectedAudioQuality,
                        availableAudioQualities = selection.availableAudioQualities,
                        audioFallbackReason = selection.audioFallbackReason,
                        emoteMap = emoteMap,
                        isLoggedIn = isLogin,
                        isVip = isVip,
                        isFollowing = cachedFollow ?: false,
                        isFavorited = false,
                        isLiked = cachedLike ?: false,
                        likeStatusKnown = cachedLike != null,
                        followStatusKnown = cachedFollow != null,
                        coinCount = 0,
                        duration = resolveVideoLoadDurationMs(
                            playUrlDurationMs = playData.timelength,
                            info = info,
                        ),
                        aiAudio = playData.aiAudio,
                        curAudioLang = playData.curLanguage,
                        adaptiveDashSource = selection.adaptiveDashSource,
                        lastPlayCid = history?.lastPlayCid ?: playData.lastPlayCid ?: 0L,
                        serverPositionMs = history?.resumePositionMs(info.cid),
                    )
                },
                onFailure = { e ->
                    val error = VideoLoadError.fromException(e)
                    if (error.isRetryable()) {
                        PlaybackCooldownManager.recordFailure(bvid, e.message ?: "unknown")
                    }
                    VideoLoadResult.Error(
                        error = error,
                        canRetry = error.isRetryable(),
                    )
                },
            )
        } catch (e: CancellationException) {
            PlatformLog.d(TAG, "加载已取消: $bvid")
            throw e
        } catch (e: Exception) {
            val error = VideoLoadError.fromException(e)
            if (error.isRetryable()) {
                PlaybackCooldownManager.recordFailure(bvid, e.message ?: "exception")
            }
            return VideoLoadResult.Error(
                error = error,
                canRetry = error.isRetryable(),
            )
        }
    }

    fun getCachedPosition(bvid: String, cid: Long = 0L): Long =
        progressManager.getCachedPosition(bvid, cid)

    fun savePosition(bvid: String, cid: Long = 0L) {
        val pos = getCurrentPosition()
        if (bvid.isNotEmpty() && pos > 0L) {
            progressManager.savePosition(
                bvid = bvid,
                cid = cid,
                positionMs = pos,
                durationMs = getDuration(),
            )
        }
    }

    fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        seekTo: Long = 0L,
        playWhenReady: Boolean = true,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap(),
    ) {
        playDashVideo(
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            adaptiveDashSource = null,
            seekTo = seekTo,
            playWhenReady = playWhenReady,
            cdnCacheKeysByUrl = cdnCacheKeysByUrl,
        )
    }

    fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        seekTo: Long = 0L,
        playWhenReady: Boolean = true,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap(),
    ) {
        val androidAdapter = platformAdapter
        if (androidAdapter != null) {
            androidAdapter.playDashVideo(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                adaptiveDashSource = adaptiveDashSource,
                seekTo = seekTo,
                playWhenReady = playWhenReady,
                cdnCacheKeysByUrl = cdnCacheKeysByUrl,
                dashSegmentRequestsEnabled = resolveDashSegmentRequestsEnabled(),
            )
            return
        }
        val engine = playerEngine ?: return
        engine.load(
            PlaybackMediaSource.Dash(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                headers = DefaultPlaybackHeaders.bilibili(),
                startPositionMs = seekTo.coerceAtLeast(0L),
                manifestXml = adaptiveDashSource?.manifest,
            ),
            playWhenReady = playWhenReady,
        )
    }

    fun playVideo(url: String, seekTo: Long = 0L, playWhenReady: Boolean = true) {
        val androidAdapter = platformAdapter
        if (androidAdapter != null) {
            androidAdapter.playVideo(url, seekTo, playWhenReady)
            return
        }
        val engine = playerEngine ?: return
        engine.load(
            PlaybackMediaSource.Single(
                url = url,
                headers = DefaultPlaybackHeaders.bilibili(),
                startPositionMs = seekTo.coerceAtLeast(0L),
            ),
            playWhenReady = playWhenReady,
        )
    }

    fun changeQualityFromCache(
        qualityId: Int,
        cachedVideos: List<DashVideo>,
        cachedAudios: List<DashAudio>,
        cachedDash: Dash? = null,
        currentPos: Long,
        durationMs: Long = 0L,
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        audioQualityPreference: Int = -1,
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(currentPlatformContext()),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(currentPlatformContext()),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(currentPlatformContext()),
        isDolbyAudioSupported: Boolean = MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        playWhenReady: Boolean = true,
        applyToPlayer: Boolean = true,
    ): QualitySwitchResult? {
        if (cachedVideos.isEmpty()) {
            PlatformLog.d(TAG, "changeQualityFromCache: cache is EMPTY, returning null")
            return null
        }
        val effectivePlaybackQualityMode = if (
            playbackQualityMode is PlaybackQualityMode.AUTO && qualityId > 0
        ) {
            PlaybackQualityMode.LOCKED(qualityId)
        } else {
            playbackQualityMode
        }

        val availableIds = cachedVideos.filter { it.getValidUrl().isNotBlank() }
            .map { it.id }.distinct().sortedDescending()
        PlatformLog.d(TAG, "changeQualityFromCache: target=$qualityId, available=$availableIds")

        val requestedQuality = qualityId.takeIf { it > 0 } ?: availableIds.firstOrNull() ?: return null
        val playableVideos = videoTrackFilter(cachedVideos)
        val exactQualityVideos = if (effectivePlaybackQualityMode is PlaybackQualityMode.AUTO) {
            playableVideos
        } else {
            playableVideos.filter { it.id == requestedQuality }
        }
        if (exactQualityVideos.isEmpty()) {
            PlatformLog.d(TAG, "Cache exact match missing for $qualityId, fallback to API")
            return null
        }

        val match = Dash(video = exactQualityVideos).getBestVideo(
            targetQn = requestedQuality,
            preferCodec = videoCodecPreference,
            secondPreferCodec = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
        ) ?: run {
            PlatformLog.d(TAG, "Cache exact match has no playable URL for $qualityId")
            return null
        }

        PlatformLog.d(TAG, "Match found in cache: quality=${match.id}, codec=${match.codecs.ifBlank { "unknown" }}")
        val videoUrl = match.getValidUrl()

        val dashCatalog = cachedDash ?: Dash(video = cachedVideos, audio = cachedAudios)
        val audioSelection = resolveAudioStreamSelection(
            dash = dashCatalog,
            requestedAudioQuality = audioQualityPreference,
            playbackSpeed = playbackSpeed,
            isDolbyAudioSupported = isDolbyAudioSupported,
            isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded,
        )
        val dashAudio = audioSelection.selected?.track

        val audioUrl = dashAudio?.getValidUrl()
        val adaptiveDashSource = buildAdaptiveDashPlaybackSource(
            durationMs = durationMs,
            minBufferTimeMs = 1500L,
            dash = dashCatalog.copy(video = playableVideos),
            targetQuality = requestedQuality,
            audioQualityPreference = audioSelection.effectivePreferenceId,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = effectivePlaybackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
        )
        if (videoUrl.isNotEmpty()) {
            if (applyToPlayer) {
                playDashVideo(
                    videoUrl = videoUrl,
                    audioUrl = audioUrl,
                    adaptiveDashSource = adaptiveDashSource,
                    seekTo = currentPos,
                    playWhenReady = playWhenReady,
                )
            }
            return QualitySwitchResult(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                actualQuality = match.id,
                wasFallback = false,
                adaptiveDashSource = adaptiveDashSource,
                cachedDashVideos = cachedVideos,
                cachedDashAudios = collectAudioStreamCandidates(
                    dash = dashCatalog,
                    isDolbyAudioSupported = isDolbyAudioSupported,
                    isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded,
                ).map { it.track },
                cachedDash = dashCatalog,
                requestedAudioQuality = audioSelection.requestedPreferenceId,
                selectedAudioQuality = audioSelection.selectedPreferenceId,
                availableAudioQualities = audioSelection.availableOptions,
                audioFallbackReason = audioSelection.fallbackReason,
                switchableQualityIds = availableIds,
            )
        }

        PlatformLog.d(TAG, "Target quality $qualityId not in cache, returning null to trigger API request")
        return null
    }

    suspend fun changeQualityFromApi(
        bvid: String,
        cid: Long,
        qualityId: Int,
        currentPos: Long,
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        audioQualityPreference: Int = -1,
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(currentPlatformContext()),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(currentPlatformContext()),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(currentPlatformContext()),
        isDolbyAudioSupported: Boolean = MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        playWhenReady: Boolean = true,
        applyToPlayer: Boolean = true,
    ): QualitySwitchResult? {
        PlatformLog.d(TAG, "changeQualityFromApi: bvid=$bvid, cid=$cid, target=$qualityId")
        val effectivePlaybackQualityMode = if (
            playbackQualityMode is PlaybackQualityMode.AUTO && qualityId > 0
        ) {
            PlaybackQualityMode.LOCKED(qualityId)
        } else {
            playbackQualityMode
        }

        val playUrlData = VideoRepository.getPlayUrlData(bvid, cid, qualityId) ?: run {
            PlatformLog.d(TAG, "getPlayUrlData returned null")
            return null
        }

        val returnedQuality = playUrlData.quality
        val acceptQualities = playUrlData.accept_quality
        val dashVideoIds = playUrlData.dash?.video?.map { it.id }?.distinct()?.sortedDescending()
        PlatformLog.d(TAG, "API returned: quality=$returnedQuality, accept_quality=$acceptQualities")
        PlatformLog.d(TAG, "DASH videos available: $dashVideoIds")

        val selection = resolvePlaybackSelection(
            playUrlData = playUrlData,
            targetQuality = qualityId,
            audioQualityPreference = audioQualityPreference,
            playbackSpeed = playbackSpeed,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = effectivePlaybackQualityMode,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
            isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded,
        ) ?: run {
            PlatformLog.d(TAG, "Video URL is empty")
            return null
        }

        if (applyToPlayer && selection.isDashPlayback) {
            playDashVideo(
                videoUrl = selection.videoUrl,
                audioUrl = selection.audioUrl,
                adaptiveDashSource = selection.adaptiveDashSource,
                seekTo = currentPos,
                playWhenReady = playWhenReady,
            )
        } else if (applyToPlayer) {
            playVideo(selection.videoUrl, currentPos, playWhenReady = playWhenReady)
        }

        PlatformLog.d(TAG, "Quality switch result: target=$qualityId, actual=${selection.actualQuality}")

        return QualitySwitchResult(
            videoUrl = selection.videoUrl,
            audioUrl = selection.audioUrl,
            actualQuality = selection.actualQuality,
            wasFallback = selection.actualQuality != qualityId,
            adaptiveDashSource = selection.adaptiveDashSource,
            cachedDashVideos = selection.cachedDashVideos,
            cachedDashAudios = selection.cachedDashAudios,
            cachedDash = selection.cachedDash,
            requestedAudioQuality = selection.requestedAudioQuality,
            selectedAudioQuality = selection.selectedAudioQuality,
            availableAudioQualities = selection.availableAudioQualities,
            audioFallbackReason = selection.audioFallbackReason,
            switchableQualityIds = selection.switchableQualityIds,
            qualityIds = selection.qualityIds,
            qualityLabels = selection.qualityLabels,
            vipQualityIds = selection.vipQualityIds,
        )
    }

    fun getCurrentPosition(): Long =
        platformAdapter?.getCurrentPosition() ?: playerEngine?.state?.value?.positionMs ?: 0L

    fun getDuration(): Long =
        (platformAdapter?.getDuration() ?: playerEngine?.state?.value?.durationMs ?: 0L).coerceAtLeast(0L)

    fun seekTo(position: Long, resumePlayback: Boolean = false) {
        platformAdapter?.let {
            it.seekTo(position, resumePlayback)
            return
        }
        val engine = playerEngine ?: return
        engine.seekTo(position)
        if (resumePlayback) engine.play()
    }

    suspend fun resolveDownloadPlaybackSelection(
        playUrlData: PlayUrlData,
        targetQuality: Int,
        audioQualityPreference: Int,
    ): PlaybackSelectionResult? = withContext(Dispatchers.Default) {
        val supportsDolbyVision = MediaUtils.isDolbyVisionSupported(currentPlatformContext())
        if (targetQuality == 126 && !supportsDolbyVision) return@withContext null
        resolvePlaybackSelection(
            playUrlData = playUrlData,
            targetQuality = targetQuality,
            audioQualityPreference = audioQualityPreference,
            isDolbyVisionSupported = supportsDolbyVision,
        )?.takeIf { it.isDashPlayback && it.actualQuality == targetQuality && !it.audioUrl.isNullOrBlank() }
    }

    fun resolvePlaybackSelection(
        playUrlData: PlayUrlData,
        targetQuality: Int,
        audioQualityPreference: Int = -1,
        playbackSpeed: Float = 1.0f,
        videoCodecPreference: String = "hev1",
        videoSecondCodecPreference: String = "avc1",
        playbackQualityMode: PlaybackQualityMode = PlaybackQualityMode.AUTO,
        isHevcSupported: Boolean = MediaUtils.isHevcSupportedForPlayback(currentPlatformContext()),
        isAv1Supported: Boolean = MediaUtils.isAv1SupportedForPlayback(currentPlatformContext()),
        isDolbyVisionSupported: Boolean = MediaUtils.isDolbyVisionSupported(currentPlatformContext()),
        isDolbyAudioSupported: Boolean = MediaUtils.isDolbyAtmosAudioSupported(),
        isDolbyAudioSoftwareDecoded: Boolean = MediaUtils.isDolbySoftwareAudioDecoderRequired(),
        allowPremiumApiOnlyQualities: Boolean = !VideoRepository.isAppApiCoolingDown(),
        lockSelectedQuality: Boolean = false,
    ): PlaybackSelectionResult? {
        val playableDash = playUrlData.dash?.let { dash ->
            val tracks = videoTrackFilter(dash.video)
            if (dash.video.isNotEmpty() && tracks.isEmpty()) return null
            dash.copy(video = tracks)
        }
        val dashVideo = playableDash?.getBestVideo(
            targetQuality,
            preferCodec = videoCodecPreference,
            secondPreferCodec = videoSecondCodecPreference,
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
        )
        val audioSelection = playUrlData.dash?.let { dash ->
            resolveAudioStreamSelection(
                dash = dash,
                requestedAudioQuality = audioQualityPreference,
                playbackSpeed = playbackSpeed,
                isDolbyAudioSupported = isDolbyAudioSupported,
                isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded,
            )
        }
        val dashAudio = audioSelection?.selected?.track
        val videoUrl = getValidVideoUrl(dashVideo, playUrlData)
        if (videoUrl.isBlank()) return null

        val qualitySelectionState = buildQualitySelectionState(
            apiQualities = playUrlData.advertisedVideoQualityIds(),
            dashVideoIds = playUrlData.playableVideoQualityIds(),
            allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities,
        )
        val adaptiveDashSource = buildAdaptiveDashPlaybackSource(
            durationMs = playUrlData.timelength,
            minBufferTimeMs = playUrlData.dash?.minBufferTime?.times(1000f)?.toLong() ?: 1500L,
            dash = playableDash,
            targetQuality = targetQuality,
            audioQualityPreference = audioSelection?.effectivePreferenceId ?: audioQualityPreference,
            videoCodecPreference = videoCodecPreference,
            videoSecondCodecPreference = videoSecondCodecPreference,
            playbackQualityMode = if (lockSelectedQuality && dashVideo != null) {
                PlaybackQualityMode.LOCKED(dashVideo.id)
            } else {
                playbackQualityMode
            },
            isHevcSupported = isHevcSupported,
            isAv1Supported = isAv1Supported,
            isDolbyVisionSupported = isDolbyVisionSupported,
            isDolbyAudioSupported = isDolbyAudioSupported,
        )
        return PlaybackSelectionResult(
            videoUrl = videoUrl,
            audioUrl = dashAudio?.getValidUrl(),
            actualQuality = dashVideo?.id ?: playUrlData.quality,
            isDashPlayback = dashVideo != null,
            adaptiveDashSource = adaptiveDashSource,
            cachedDashVideos = playUrlData.dash?.video ?: emptyList(),
            cachedDashAudios = playUrlData.dash
                ?.let { dash ->
                    collectAudioStreamCandidates(
                        dash = dash,
                        isDolbyAudioSupported = isDolbyAudioSupported,
                        isDolbyAudioSoftwareDecoded = isDolbyAudioSoftwareDecoded,
                    )
                }
                ?.map { it.track }
                .orEmpty(),
            cachedDash = playUrlData.dash,
            requestedAudioQuality = audioSelection?.requestedPreferenceId ?: audioQualityPreference,
            selectedAudioQuality = audioSelection?.selectedPreferenceId ?: -1,
            availableAudioQualities = audioSelection?.availableOptions.orEmpty(),
            audioFallbackReason = audioSelection?.fallbackReason,
            switchableQualityIds = qualitySelectionState.switchableQualityIds,
            qualityIds = qualitySelectionState.qualityIds,
            qualityLabels = qualitySelectionState.qualityLabels,
            vipQualityIds = playUrlData.vipVideoQualityIds(),
            videoCodec = dashVideo?.codecs,
            videoBandwidth = dashVideo?.bandwidth,
            audioBandwidth = dashAudio?.bandwidth,
        )
    }

    private fun buildAdaptiveDashPlaybackSource(
        durationMs: Long,
        minBufferTimeMs: Long,
        dash: Dash?,
        targetQuality: Int,
        audioQualityPreference: Int,
        videoCodecPreference: String,
        videoSecondCodecPreference: String,
        playbackQualityMode: PlaybackQualityMode,
        isHevcSupported: Boolean,
        isAv1Supported: Boolean,
        isDolbyVisionSupported: Boolean,
        isDolbyAudioSupported: Boolean,
    ): AdaptiveDashPlaybackSource? {
        val adaptiveTrackSet = dash?.let { sourceDash ->
            buildAdaptiveDashTrackSet(
                dash = sourceDash,
                mode = playbackQualityMode,
                autoQualityCap = targetQuality,
                preferredAudioQuality = audioQualityPreference,
                preferredVideoCodec = videoCodecPreference,
                secondaryVideoCodec = videoSecondCodecPreference,
                isHevcSupported = isHevcSupported,
                isAv1Supported = isAv1Supported,
                isDolbyVisionSupported = isDolbyVisionSupported,
                isDolbyAudioSupported = isDolbyAudioSupported,
            )
        } ?: return null

        if (adaptiveTrackSet.videoTracks.isEmpty()) return null

        return AdaptiveDashPlaybackSource(
            manifest = buildLocalDashManifest(
                durationMs = durationMs,
                minBufferTimeMs = minBufferTimeMs,
                videoTracks = adaptiveTrackSet.videoTracks,
                audioTracks = adaptiveTrackSet.audioTracks,
            ),
            videoTracks = adaptiveTrackSet.videoTracks,
            audioTracks = adaptiveTrackSet.audioTracks,
            playbackQualityMode = playbackQualityMode,
        )
    }

    private fun currentPlatformContext(): PlatformContext? =
        appContext ?: NetworkModule.appContext ?: AppRuntimeContext.getOrNull()

    private fun resolveDashSegmentRequestsEnabled(): Boolean {
        val context = currentPlatformContext() ?: return true
        return PlayerSettingsCache.isDashSegmentRequestsEnabled(context)
    }

    private fun getValidVideoUrl(dashVideo: DashVideo?, playData: PlayUrlData): String {
        return dashVideo?.getValidUrl()?.takeIf { it.isNotEmpty() }
            ?: playData.dash?.video?.firstOrNull()?.baseUrl?.takeIf { it.isNotEmpty() }
            ?: playData.dash?.video?.firstOrNull()?.backupUrl?.firstOrNull()?.takeIf { it.isNotEmpty() }
            ?: playData.durl?.firstOrNull()?.url?.takeIf { it.isNotEmpty() }
            ?: playData.durl?.firstOrNull()?.backupUrl?.firstOrNull()
            ?: ""
    }

    fun mergeQualityOptions(
        apiQualities: List<Int>,
        dashVideoIds: List<Int>,
        allowPremiumApiOnlyQualities: Boolean = true,
    ): QualityMergeResult {
        val normalizedApi = apiQualities.distinct().sortedDescending()
        val normalizedDash = dashVideoIds.distinct().sortedDescending()

        val apiOnlyHighQualities = normalizedApi.filter { qualityId ->
            qualityId >= API_ONLY_VISIBLE_QUALITY_FLOOR &&
                qualityId !in normalizedDash &&
                (qualityId < PREMIUM_API_ONLY_QUALITY_FLOOR || allowPremiumApiOnlyQualities)
        }

        val mergedQualityIds = (normalizedApi + normalizedDash)
            .distinct()
            .sortedDescending()
            .filter { qualityId ->
                qualityId in normalizedDash ||
                    qualityId < PREMIUM_API_ONLY_QUALITY_FLOOR ||
                    allowPremiumApiOnlyQualities
            }

        return QualityMergeResult(
            switchableQualities = normalizedDash,
            apiOnlyHighQualities = apiOnlyHighQualities,
            mergedQualityIds = mergedQualityIds,
        )
    }

    fun buildQualitySelectionState(
        apiQualities: List<Int>,
        dashVideoIds: List<Int>,
        allowPremiumApiOnlyQualities: Boolean = true,
    ): QualitySelectionState {
        val qualityMergeResult = mergeQualityOptions(
            apiQualities = apiQualities,
            dashVideoIds = dashVideoIds,
            allowPremiumApiOnlyQualities = allowPremiumApiOnlyQualities,
        )
        val mergedQualityIds = qualityMergeResult.mergedQualityIds
        return QualitySelectionState(
            qualityIds = mergedQualityIds,
            qualityLabels = mergedQualityIds.map(qualityManager::getQualityLabel),
            switchableQualityIds = qualityMergeResult.switchableQualities,
        )
    }

    fun resolveAutoHighestTargetQuality(
        playableQualities: List<Int>,
        isHdrSupported: Boolean,
        isDolbyVisionSupported: Boolean,
    ): Int {
        return playableQualities.filter { qn ->
            when (qn) {
                126 -> isDolbyVisionSupported
                125, 129 -> isHdrSupported
                else -> qn > 0
            }
        }.maxOrNull() ?: 64
    }

    fun buildPlaybackSelectionSummary(
        bvid: String,
        cid: Long,
        defaultQuality: Int,
        targetQuality: Int,
        returnedQuality: Int,
        selectedDashQuality: Int?,
        selectedDashCodec: String? = null,
        selectedDashBandwidth: Int? = null,
        selectedAudioBandwidth: Int? = null,
        mergedQualityIds: List<Int>,
        isLoggedIn: Boolean,
        isVip: Boolean,
    ): String {
        val streamSummary = buildString {
            if (!selectedDashCodec.isNullOrBlank()) {
                append(" selectedCodec=$selectedDashCodec")
            }
            if (selectedDashBandwidth != null && selectedDashBandwidth > 0) {
                append(" selectedBandwidth=$selectedDashBandwidth")
            }
            if (selectedAudioBandwidth != null && selectedAudioBandwidth > 0) {
                append(" selectedAudioBandwidth=$selectedAudioBandwidth")
            }
        }
        return "PLAY_DIAG playback_selection bvid=$bvid cid=$cid default=$defaultQuality target=$targetQuality " +
            "returned=$returnedQuality selectedDash=${selectedDashQuality ?: "null"}$streamSummary " +
            "merged=$mergedQualityIds isLoggedIn=$isLoggedIn isVip=$isVip"
    }
}
