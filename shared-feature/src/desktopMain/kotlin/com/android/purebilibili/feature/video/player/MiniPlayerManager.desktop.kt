package com.android.purebilibili.feature.video.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import kotlin.concurrent.Volatile

actual class MiniPlayerManager private constructor(private val context: PlatformContext) {
    actual companion object {
        @Volatile
        private var instance: MiniPlayerManager? = null

        actual fun getInstance(context: PlatformContext): MiniPlayerManager {
            return instance ?: synchronized(this) {
                instance ?: MiniPlayerManager(context).also { instance = it }
            }
        }

        actual fun getInstanceOrNull(): MiniPlayerManager? = instance
    }

    @Volatile
    private var coordinator: SharedPlaybackEngineCoordinator? = null

    private var _isActive by mutableStateOf(false)
    actual val isActive: Boolean get() = _isActive

    private var _isMiniMode by mutableStateOf(false)
    actual val isMiniMode: Boolean get() = _isMiniMode

    private var _isLiveMode by mutableStateOf(false)
    actual val isLiveMode: Boolean get() = _isLiveMode

    private var _isPlaying by mutableStateOf(false)
    actual val isPlaying: Boolean get() = _isPlaying

    actual var isNavigatingToVideo by mutableStateOf(false)

    private var _currentPosition by mutableLongStateOf(0L)
    actual val currentPosition: Long get() = _currentPosition

    private var _duration by mutableLongStateOf(0L)
    actual val duration: Long get() = _duration

    private var _progress by mutableFloatStateOf(0f)
    actual val progress: Float get() = _progress

    private var _currentBvid by mutableStateOf<String?>(null)
    actual val currentBvid: String? get() = _currentBvid

    private var _currentCid by mutableLongStateOf(0L)
    actual val currentCid: Long get() = _currentCid

    private var _currentAid by mutableLongStateOf(0L)
    actual val currentAid: Long get() = _currentAid

    private var _currentRoomId by mutableLongStateOf(0L)
    actual val currentRoomId: Long get() = _currentRoomId

    private var _currentTitle by mutableStateOf("")
    actual val currentTitle: String get() = _currentTitle

    private var _currentCover by mutableStateOf("")
    actual val currentCover: String get() = _currentCover

    private var _currentOwner by mutableStateOf("")
    actual val currentOwner: String get() = _currentOwner

    private var _currentLiveUname by mutableStateOf("")
    actual val currentLiveUname: String get() = _currentLiveUname

    private var _videoWidth by mutableIntStateOf(0)
    actual val videoWidth: Int get() = _videoWidth

    private var _videoHeight by mutableIntStateOf(0)
    actual val videoHeight: Int get() = _videoHeight

    private var _videoAspectRatio by mutableFloatStateOf(16f / 9f)
    actual val videoAspectRatio: Float get() = _videoAspectRatio

    private var _isRemoteAudioActive by mutableStateOf(false)
    actual val isRemoteAudioActive: Boolean get() = _isRemoteAudioActive

    private var _cachedUiState: VideoPlaybackUiState.Success? = null
    actual val cachedUiState: VideoPlaybackUiState.Success? get() = _cachedUiState

    var onNavigateNextCallback: ((PlaylistItem) -> Unit)? = null
    var onNavigatePreviousCallback: ((PlaylistItem) -> Unit)? = null

    fun attachCoordinator(coordinator: SharedPlaybackEngineCoordinator) {
        this.coordinator = coordinator
        val st = coordinator.engine.state.value
        _isPlaying = st.playing
        _currentPosition = st.positionMs
        _duration = st.durationMs
        _progress = if (st.durationMs > 0L) (st.positionMs.toFloat() / st.durationMs).coerceIn(0f, 1f) else 0f
        if (st.decoderStats.width > 0 && st.decoderStats.height > 0) {
            _videoWidth = st.decoderStats.width
            _videoHeight = st.decoderStats.height
            _videoAspectRatio = st.decoderStats.width.toFloat() / st.decoderStats.height.toFloat()
        }
        _isActive = st.status != PlayerEngineStatus.IDLE && st.status != PlayerEngineStatus.RELEASED
    }

    fun setVideoInfo(
        bvid: String,
        title: String,
        cover: String,
        owner: String,
        cid: Long,
        aid: Long = 0L,
        uiState: VideoPlaybackUiState.Success? = null,
    ) {
        _currentBvid = bvid
        _currentTitle = title
        _currentCover = cover
        _currentOwner = owner
        _currentCid = cid
        _currentAid = aid
        _isLiveMode = false
        _currentRoomId = 0L
        _currentLiveUname = ""
        if (uiState != null) _cachedUiState = uiState
        _isActive = true
    }

    fun setLiveInfo(
        roomId: Long,
        title: String,
        cover: String,
        uname: String,
    ) {
        _isLiveMode = true
        _currentRoomId = roomId
        _currentTitle = title
        _currentCover = cover
        _currentLiveUname = uname
        _currentOwner = uname
        _currentBvid = null
        _currentCid = 0L
        _currentAid = 0L
        _isActive = true
    }

    actual fun togglePlayPause(): Boolean {
        val activeCoordinator = coordinator ?: return false
        val currentlyPlaying = activeCoordinator.engine.state.value.playing
        if (currentlyPlaying) {
            activeCoordinator.engine.pause()
            _isPlaying = false
        } else {
            activeCoordinator.engine.play()
            _isPlaying = true
        }
        return true
    }

    actual fun pausePlayback(): Boolean {
        val activeCoordinator = coordinator ?: return false
        activeCoordinator.engine.pause()
        _isPlaying = false
        return true
    }

    actual fun seekTo(position: Long) {
        val safePos = position.coerceAtLeast(0L)
        coordinator?.engine?.seekTo(safePos)
        _currentPosition = safePos
        if (_duration > 0L) {
            _progress = (safePos.toFloat() / _duration.toFloat()).coerceIn(0f, 1f)
        }
    }

    actual fun playNext(): Boolean {
        val nextItem = PlaylistManager.playNext() ?: return false
        onNavigateNextCallback?.invoke(nextItem)
        return true
    }

    actual fun playPrevious(): Boolean {
        val prevItem = PlaylistManager.playPrevious() ?: return false
        onNavigatePreviousCallback?.invoke(prevItem)
        return true
    }

    actual fun togglePlayMode(): PlayMode = PlaylistManager.togglePlayMode()

    actual fun getPlayMode(): PlayMode = PlaylistManager.playMode.value

    actual fun enterMiniMode(forced: Boolean) {
        if (_isActive || forced) {
            _isMiniMode = true
        }
    }

    actual fun exitMiniMode(animate: Boolean) {
        _isMiniMode = false
    }

    actual fun dismiss() {
        _isMiniMode = false
        _isActive = false
        _isPlaying = false
        coordinator?.engine?.pause()
    }

    actual fun release() {
        dismiss()
        coordinator?.close()
        coordinator = null
        _cachedUiState = null
        _currentBvid = null
        _currentCid = 0L
        _currentAid = 0L
        _currentRoomId = 0L
        _currentTitle = ""
        _currentCover = ""
        _currentOwner = ""
        _currentLiveUname = ""
    }
}
