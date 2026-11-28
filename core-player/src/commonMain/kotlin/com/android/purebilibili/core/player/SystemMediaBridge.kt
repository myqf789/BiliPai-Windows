package com.android.purebilibili.core.player

data class SystemMediaMetadata(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
)

data class SystemMediaPlaybackState(
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val rate: Float = 1f,
)

enum class SystemMediaCommand {
    PLAY,
    PAUSE,
    TOGGLE_PLAY_PAUSE,
    NEXT,
    PREVIOUS,
    STOP,
    SEEK_TO,
}

fun interface SystemMediaCommandHandler {
    fun onCommand(command: SystemMediaCommand, positionMs: Long?)
}

interface SystemMediaBridge : AutoCloseable {
    fun updateMetadata(metadata: SystemMediaMetadata)

    fun updatePlaybackState(state: SystemMediaPlaybackState)

    fun setCommandHandler(handler: SystemMediaCommandHandler?)

    override fun close()
}

object NoOpSystemMediaBridge : SystemMediaBridge {
    override fun updateMetadata(metadata: SystemMediaMetadata) = Unit

    override fun updatePlaybackState(state: SystemMediaPlaybackState) = Unit

    override fun setCommandHandler(handler: SystemMediaCommandHandler?) = Unit

    override fun close() = Unit
}
