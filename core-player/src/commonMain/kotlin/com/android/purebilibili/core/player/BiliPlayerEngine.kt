package com.android.purebilibili.core.player

import kotlinx.coroutines.flow.StateFlow

object DefaultPlaybackHeaders {
    const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    const val REFERER = "https://www.bilibili.com/"

    fun bilibili(): Map<String, String> = mapOf(
        "User-Agent" to USER_AGENT,
        "Referer" to REFERER,
    )
}

enum class PlayerEngineStatus {
    IDLE,
    LOADING,
    BUFFERING,
    READY,
    ENDED,
    FAILED,
    RELEASED,
}

enum class PlayerDecoderBackend {
    UNKNOWN,
    HARDWARE,
    SOFTWARE,
    DISABLED,
}

data class PlayerDecoderStats(
    val backend: PlayerDecoderBackend = PlayerDecoderBackend.UNKNOWN,
    val codecName: String = "",
    val hwdecCurrent: String = "",
    val videoOutputDriver: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 0.0,
    val droppedFrames: Long = 0L,
)

sealed interface PlaybackMediaSource {
    val headers: Map<String, String>
    val startPositionMs: Long

    data class Single(
        val url: String,
        override val headers: Map<String, String> = DefaultPlaybackHeaders.bilibili(),
        override val startPositionMs: Long = 0L,
        val mimeType: String? = null,
    ) : PlaybackMediaSource

    data class Dash(
        val videoUrl: String,
        val audioUrl: String? = null,
        override val headers: Map<String, String> = DefaultPlaybackHeaders.bilibili(),
        override val startPositionMs: Long = 0L,
        val videoQualityId: Int = 0,
        val audioQualityId: Int = -1,
        val manifestXml: String? = null,
    ) : PlaybackMediaSource

    data class Segmented(
        val segmentUrls: List<String>,
        override val headers: Map<String, String> = DefaultPlaybackHeaders.bilibili(),
        override val startPositionMs: Long = 0L,
        val segmentDurationsMs: List<Long> = emptyList(),
    ) : PlaybackMediaSource

    data class Live(
        val url: String,
        override val headers: Map<String, String> = DefaultPlaybackHeaders.bilibili(),
        val lowLatency: Boolean = true,
    ) : PlaybackMediaSource {
        override val startPositionMs: Long = 0L
    }
}

data class PlayerEngineState(
    val status: PlayerEngineStatus = PlayerEngineStatus.IDLE,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val videoEnabled: Boolean = true,
    val canSeek: Boolean = false,
    val attachedWindowHandle: Long = 0L,
    val externalSubtitlePath: String? = null,
    val externalSubtitleVisible: Boolean = true,
    val danmakuAssTrackPath: String? = null,
    val activeAnime4KShaders: List<String> = emptyList(),
    val decoderStats: PlayerDecoderStats = PlayerDecoderStats(),
    val errorCode: Int = 0,
    val errorMessage: String? = null,
)

interface BiliPlayerEngine : AutoCloseable {
    val state: StateFlow<PlayerEngineState>

    fun load(source: PlaybackMediaSource, playWhenReady: Boolean = true)

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    fun setSpeed(speed: Float)

    fun setVolume(volume: Float)

    fun setMute(muted: Boolean)

    fun setVideoEnabled(enabled: Boolean)

    fun setHardwareDecodeEnabled(enabled: Boolean) {}

    fun setAnime4KShaders(paths: List<String>)

    fun addExternalSubtitle(path: String)

    fun setExternalSubtitleVisible(visible: Boolean)

    fun setDanmakuAssTrack(path: String)

    fun reloadDanmakuAssTrack()

    fun attachWindowHandle(hwnd: Long)

    override fun close()
}
