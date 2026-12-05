package com.android.purebilibili.feature.video.player

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState

/**
 * Cross-platform mini-player & background playback manager (`#132`/`#133` public export).
 */
expect class MiniPlayerManager {
    val isActive: Boolean
    val isMiniMode: Boolean
    val isLiveMode: Boolean
    val isPlaying: Boolean
    var isNavigatingToVideo: Boolean
    val currentPosition: Long
    val duration: Long
    val progress: Float
    val currentBvid: String?
    val currentCid: Long
    val currentAid: Long
    val currentRoomId: Long
    val currentTitle: String
    val currentCover: String
    val currentOwner: String
    val currentLiveUname: String
    val videoWidth: Int
    val videoHeight: Int
    val videoAspectRatio: Float
    val isRemoteAudioActive: Boolean
    val cachedUiState: VideoPlaybackUiState.Success?

    fun togglePlayPause(): Boolean
    fun pausePlayback(): Boolean
    fun seekTo(position: Long)
    fun playNext(): Boolean
    fun playPrevious(): Boolean
    fun togglePlayMode(): PlayMode
    fun getPlayMode(): PlayMode
    fun enterMiniMode(forced: Boolean = false)
    fun exitMiniMode(animate: Boolean = true)
    fun dismiss()
    fun release()

    companion object {
        fun getInstance(context: PlatformContext): MiniPlayerManager
        fun getInstanceOrNull(): MiniPlayerManager?
    }
}
