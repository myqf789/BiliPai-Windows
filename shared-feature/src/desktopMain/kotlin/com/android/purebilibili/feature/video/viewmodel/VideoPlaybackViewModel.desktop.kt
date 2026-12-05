package com.android.purebilibili.feature.video.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoadConfig
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoadResult
import com.android.purebilibili.feature.video.playback.loader.PlaybackLoader
import com.android.purebilibili.feature.video.playback.loader.PlaybackRequest
import com.android.purebilibili.feature.video.playback.policy.OnlineCountMediaKey
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkConsumer
import com.android.purebilibili.feature.video.policy.resolveFavoriteFolderMediaId
import com.android.purebilibili.feature.video.usecase.VideoPlaybackUseCase
import com.android.purebilibili.feature.video.usecase.resolveVideoLoadDurationMs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Desktop (`libmpv` / `BiliPlayerEngine`) implementation of [VideoPlaybackViewModel],
 * providing video detail loading, favorite-folder management, online viewer counts,
 * comment-sent broadcast, and UI work consumer coordination.
 */
actual class VideoPlaybackViewModel : ViewModel() {
    actual data class CommentSentEvent actual constructor(
        actual val aid: Long,
        actual val account: AccountSessionIdentity,
        actual val reply: ReplyItem?,
    )

    private val playbackUseCase = VideoPlaybackUseCase()
    private val playbackLoader = PlaybackLoader.from(playbackUseCase)
    private var loadJob: Job? = null
    private var onlineCountJob: Job? = null

    private val _uiState = MutableStateFlow<VideoPlaybackUiState>(VideoPlaybackUiState.Loading.Initial)
    actual val uiState: StateFlow<VideoPlaybackUiState> = _uiState.asStateFlow()

    private val _commentSentEvent = Channel<CommentSentEvent>(Channel.BUFFERED)
    actual val commentSentEvent: Flow<CommentSentEvent> = _commentSentEvent.receiveAsFlow()

    private val _favoriteFolderDialogVisible = MutableStateFlow(false)
    actual val favoriteFolderDialogVisible: StateFlow<Boolean> = _favoriteFolderDialogVisible.asStateFlow()

    private val _favoriteFolders = MutableStateFlow<List<FavFolder>>(emptyList())
    actual val favoriteFolders: StateFlow<List<FavFolder>> = _favoriteFolders.asStateFlow()

    private val _isFavoriteFoldersLoading = MutableStateFlow(false)
    actual val isFavoriteFoldersLoading: StateFlow<Boolean> = _isFavoriteFoldersLoading.asStateFlow()

    private val _favoriteSelectedFolderIds = MutableStateFlow<Set<Long>>(emptySet())
    actual val favoriteSelectedFolderIds: StateFlow<Set<Long>> = _favoriteSelectedFolderIds.asStateFlow()

    private val _isSavingFavoriteFolders = MutableStateFlow(false)
    actual val isSavingFavoriteFolders: StateFlow<Boolean> = _isSavingFavoriteFolders.asStateFlow()

    private var initialFavoriteFolderIds: Set<Long> = emptySet()
    private val onlineCountConsumers = MutableStateFlow<Map<Any, OnlineCountMediaKey>>(emptyMap())
    private val videoUiWorkConsumers = MutableStateFlow<Map<Any, VideoUiWorkConsumer>>(emptyMap())

    fun attachPlayerEngine(engine: BiliPlayerEngine?, context: PlatformContext = AppRuntimeContext.require()) {
        playbackUseCase.initWithContext(context)
        if (engine != null) {
            playbackUseCase.attachEngine(engine)
        } else {
            playbackUseCase.playerEngine = null
        }
    }

    fun loadVideo(
        bvid: String,
        cid: Long = 0L,
        aid: Long = 0L,
        defaultQuality: Int = 80,
        audioQualityPreference: Int = -1,
        videoCodecPreference: String = "hev1",
        playWhenReady: Boolean = true,
        context: PlatformContext = AppRuntimeContext.require(),
    ) {
        val trimmedBvid = bvid.trim()
        if (trimmedBvid.isEmpty() && aid <= 0L) return
        playbackUseCase.initWithContext(context)
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = VideoPlaybackUiState.Loading.Initial
            val result = playbackLoader.load(
                request = PlaybackRequest.create(
                    bvid = trimmedBvid,
                    aid = aid,
                    cid = cid,
                ),
                cachedPositionMs = 0L,
                config = PlaybackLoadConfig(
                    defaultQuality = defaultQuality,
                    audioQualityPreference = audioQualityPreference,
                    videoCodecPreference = videoCodecPreference,
                    videoSecondCodecPreference = "avc1",
                    playWhenReady = playWhenReady,
                    isAv1Supported = true,
                    isHdrSupported = false,
                    isDolbyVisionSupported = false,
                ),
            )
            when (result) {
                is PlaybackLoadResult.Success -> {
                    val payload = result.payload
                    val info = payload.info
                    val videoUrls = buildList {
                        if (payload.playUrl.isNotBlank()) add(payload.playUrl)
                        payload.cachedDashVideos.forEach { if (it.baseUrl.isNotBlank()) add(it.baseUrl) }
                    }.distinct()
                    val audioUrls = buildList {
                        payload.audioUrl?.takeIf { it.isNotBlank() }?.let(::add)
                        payload.cachedDashAudios.forEach { if (it.baseUrl.isNotBlank()) add(it.baseUrl) }
                    }.distinct()
                    _uiState.value = VideoPlaybackUiState.Success(
                        info = info,
                        playUrl = payload.playUrl,
                        audioUrl = payload.audioUrl,
                        related = payload.related,
                        currentQuality = payload.quality,
                        qualityIds = payload.qualityIds,
                        qualityLabels = payload.qualityLabels,
                        cachedDashVideos = payload.cachedDashVideos,
                        cachedDashAudios = payload.cachedDashAudios,
                        emoteMap = payload.emoteMap,
                        isLoggedIn = payload.isLoggedIn,
                        isVip = payload.isVip,
                        isFollowing = payload.isFollowing,
                        isFavorited = payload.isFavorited,
                        isLiked = payload.isLiked,
                        coinCount = payload.coinCount,
                        videoDurationMs = resolveVideoLoadDurationMs(payload.duration, info),
                        startPosition = result.cachedPositionMs,
                        allVideoUrls = videoUrls,
                        allAudioUrls = audioUrls,
                        videoCodecId = payload.videoCodecId,
                        audioCodecId = payload.audioCodecId,
                    )
                }
                is PlaybackLoadResult.Error -> {
                    _uiState.value = VideoPlaybackUiState.Error(
                        error = result.error,
                        canRetry = result.canRetry,
                    )
                }
            }
        }
    }

    fun openFavoriteFolderDialog() {
        val currentAid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid ?: return
        val mid = TokenManager.midCache ?: 0L
        if (mid <= 0L) return
        _favoriteFolderDialogVisible.value = true
        viewModelScope.launch {
            _isFavoriteFoldersLoading.value = true
            try {
                ActionRepository.getFavoriteFolders(aid = currentAid)
                    .onSuccess { folders ->
                        _favoriteFolders.value = folders
                        val selected = folders
                            .filter { it.fav_state == 1 }
                            .mapTo(linkedSetOf()) { resolveFavoriteFolderMediaId(it) }
                        initialFavoriteFolderIds = selected
                        _favoriteSelectedFolderIds.value = selected
                    }
                    .onFailure { error ->
                        PlatformLog.w("DesktopPlaybackVM", "Failed to load favorite folders: ${error.message}")
                    }
            } finally {
                _isFavoriteFoldersLoading.value = false
            }
        }
    }

    actual fun dismissFavoriteFolderDialog() {
        _favoriteFolderDialogVisible.value = false
    }

    actual fun toggleFavoriteFolderSelection(folderId: Long) {
        if (folderId <= 0L) return
        _favoriteSelectedFolderIds.update { selected ->
            if (selected.contains(folderId)) selected - folderId else selected + folderId
        }
    }

    actual fun toggleFavoriteFolderSelection(folder: FavFolder) {
        toggleFavoriteFolderSelection(resolveFavoriteFolderMediaId(folder))
    }

    actual fun saveFavoriteFolderSelection() {
        if (_isSavingFavoriteFolders.value) return
        val currentAid = (_uiState.value as? VideoPlaybackUiState.Success)?.info?.aid ?: return
        val nextSelected = _favoriteSelectedFolderIds.value
        val toAdd = (nextSelected - initialFavoriteFolderIds).toList()
        val toRemove = (initialFavoriteFolderIds - nextSelected).toList()
        viewModelScope.launch {
            _isSavingFavoriteFolders.value = true
            try {
                ActionRepository.updateFavoriteFolders(
                    aid = currentAid,
                    addFolderIds = toAdd.toSet(),
                    removeFolderIds = toRemove.toSet(),
                ).onSuccess {
                    initialFavoriteFolderIds = nextSelected
                    val isFav = nextSelected.isNotEmpty()
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success && state.info.aid == currentAid) {
                            state.copy(isFavorited = isFav)
                        } else {
                            state
                        }
                    }
                    _favoriteFolderDialogVisible.value = false
                    PlatformToastBridge.show(AppRuntimeContext.require(), if (isFav) "已更新收藏夹" else "已取消收藏")
                }.onFailure { error ->
                    PlatformToastBridge.show(AppRuntimeContext.require(), error.message ?: "保存收藏失败")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                _isSavingFavoriteFolders.value = false
            }
        }
    }

    actual fun createFavoriteFolder(title: String, intro: String, isPrivate: Boolean) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            ActionRepository.createFavFolder(trimmed, intro, isPrivate)
                .onSuccess {
                    openFavoriteFolderDialog()
                }
                .onFailure { error ->
                    PlatformToastBridge.show(AppRuntimeContext.require(), error.message ?: "新建收藏夹失败")
                }
        }
    }

    fun emitCommentSent(aid: Long, reply: ReplyItem?, account: AccountSessionIdentity = TokenManager.accountIdentity.value) {
        _commentSentEvent.trySend(CommentSentEvent(aid = aid, account = account, reply = reply))
    }

    actual fun setOnlineCountConsumer(owner: Any, media: OnlineCountMediaKey?) {
        onlineCountConsumers.update { current ->
            if (media == null) current - owner else current + (owner to media)
        }
        val activeMedia = onlineCountConsumers.value.values.lastOrNull()
        onlineCountJob?.cancel()
        if (activeMedia != null) {
            onlineCountJob = viewModelScope.launch {
                val onlineText = try {
                    val response = NetworkModule.api.getOnlineCount(activeMedia.bvid, activeMedia.cid)
                    val total = response.data?.total
                    if (response.code == 0 && !total.isNullOrBlank()) {
                        "${total}人正在看"
                    } else {
                        PlatformLog.d("PlayerVM", "Online count unavailable: code=${response.code}")
                        null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (error: Throwable) {
                    PlatformLog.d("PlayerVM", "Failed to fetch online count: ${error.message}")
                    null
                }
                onlineText?.let { text ->
                    _uiState.update { state ->
                        if (state is VideoPlaybackUiState.Success &&
                            state.info.bvid == activeMedia.bvid &&
                            state.info.cid == activeMedia.cid
                        ) {
                            state.copy(onlineCount = text)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    actual fun setVideoUiWorkConsumer(owner: Any, consumer: VideoUiWorkConsumer?) {
        videoUiWorkConsumers.update { current ->
            if (consumer == null) current - owner else current + (owner to consumer)
        }
    }

    override fun onCleared() {
        loadJob?.cancel()
        onlineCountJob?.cancel()
        super.onCleared()
    }
}
