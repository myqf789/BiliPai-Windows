@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.usecase

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackHttpDataSourceFactory
import com.android.purebilibili.core.player.dash.AdaptiveDashPlaybackSource
import com.android.purebilibili.feature.video.playback.dash.IN_MEMORY_DASH_MANIFEST_URI
import com.android.purebilibili.feature.video.playback.dash.createInMemoryDashManifestDataSourceFactory
import com.android.purebilibili.feature.video.playback.session.PlaybackUserActionTracker
import com.android.purebilibili.feature.video.playback.session.recordAction
import com.android.purebilibili.feature.video.playback.session.shouldResumePlaybackAfterUserSeek
import com.android.purebilibili.feature.video.player.VideoAppPlayerBridge
import com.android.purebilibili.feature.video.ui.overlay.PlaybackUserActionType

private const val TAG = "VideoPlaybackUseCase"

fun applyPlaybackIntentAfterSourceChange(
    player: Player,
    playWhenReady: Boolean,
) {
    player.playWhenReady = playWhenReady
    if (playWhenReady) {
        player.play()
    }
}

fun playPlayerFromUserAction(player: Player) {
    PlatformLog.d(
        "VideoInputTrace",
        "play_callback state=${player.playbackState} playing=${player.isPlaying} playWhenReady=${player.playWhenReady}",
    )
    if (player.playbackState == Player.STATE_ENDED) {
        PlatformLog.d(TAG, "USER_DBG playPlayerFromUserAction restart from beginning")
        player.seekTo(0L)
    }
    playPlayerForUserIntent(player, trackUserAction = true)
}

fun pausePlayerFromUserAction(player: Player) {
    PlatformLog.d(
        "VideoInputTrace",
        "pause_callback state=${player.playbackState} playing=${player.isPlaying} playWhenReady=${player.playWhenReady}",
    )
    PlaybackUserActionTracker.recordAction(
        player = player,
        type = PlaybackUserActionType.PAUSE,
    )
    player.pause()
}

fun applyPlaybackButtonUserAction(
    player: Player,
    isShowingPauseIcon: Boolean,
) {
    val shouldPause = if (player.playbackState == Player.STATE_BUFFERING) {
        player.playWhenReady
    } else {
        isShowingPauseIcon
    }
    if (shouldPause && player.playbackState != Player.STATE_ENDED) {
        pausePlayerFromUserAction(player)
    } else {
        playPlayerFromUserAction(player)
    }
}

private fun playPlayerForUserIntent(
    player: Player,
    trackUserAction: Boolean,
    ensurePlayWhenReady: Boolean = true,
) {
    if (trackUserAction) {
        PlaybackUserActionTracker.recordAction(
            player = player,
            type = PlaybackUserActionType.PLAY,
        )
    }
    val hasMediaItems = player.mediaItemCount > 0
    if (shouldPreparePlayerBeforeExplicitPlay(player.playbackState, hasMediaItems)) {
        player.prepare()
    }
    if (ensurePlayWhenReady && !player.playWhenReady) {
        player.playWhenReady = true
    }
    player.play()
}

fun seekPlayerFromUserAction(
    player: Player,
    positionMs: Long,
    shouldResumePlaybackOverride: Boolean? = null,
) {
    val shouldResume = shouldResumePlaybackOverride ?: shouldResumePlaybackAfterUserSeek(
        playWhenReadyBeforeSeek = player.playWhenReady,
        playbackStateBeforeSeek = player.playbackState,
    )
    VideoAppPlayerBridge.logSeek(
        targetPositionMs = positionMs,
        currentPositionMs = player.currentPosition,
        bufferedPositionMs = player.bufferedPosition,
        durationMs = player.duration.coerceAtLeast(0L),
    )
    if (shouldResume) {
        player.playWhenReady = true
    }
    player.seekTo(positionMs)
    if (shouldResume) {
        playPlayerForUserIntent(
            player = player,
            trackUserAction = false,
            ensurePlayWhenReady = false,
        )
    }
}

fun togglePlayerPlaybackFromUserAction(player: Player) {
    if (player.playbackState == Player.STATE_ENDED) {
        player.seekTo(0L)
        playPlayerFromUserAction(player)
        return
    }
    if (
        shouldPauseForPlaybackToggle(
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            playbackState = player.playbackState,
        )
    ) {
        pausePlayerFromUserAction(player)
        return
    }
    playPlayerFromUserAction(player)
}

fun VideoPlaybackUseCase.attachPlayer(player: ExoPlayer) {
    player.volume = 1f
    platformAdapter = ExoPlayerPlaybackAdapter(
        player = player,
        contextProvider = { appContext ?: NetworkModule.appContext },
    )
}

private class ExoPlayerPlaybackAdapter(
    private val player: ExoPlayer,
    private val contextProvider: () -> Context?,
) : PlatformPlaybackPlayerAdapter {
    override fun getCurrentPosition(): Long = player.currentPosition

    override fun getDuration(): Long {
        val duration = player.duration
        return if (duration < 0L) 0L else duration
    }

    override fun seekTo(positionMs: Long, resumePlayback: Boolean) {
        if (resumePlayback) {
            seekPlayerFromUserAction(
                player = player,
                positionMs = positionMs,
                shouldResumePlaybackOverride = true,
            )
        } else {
            VideoAppPlayerBridge.logSeek(
                targetPositionMs = positionMs,
                currentPositionMs = player.currentPosition,
                bufferedPositionMs = player.bufferedPosition,
                durationMs = player.duration.coerceAtLeast(0L),
            )
            player.seekTo(positionMs)
        }
    }

    override fun playDashVideo(
        videoUrl: String,
        audioUrl: String?,
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        seekTo: Long,
        playWhenReady: Boolean,
        cdnCacheKeysByUrl: Map<String, String>,
        dashSegmentRequestsEnabled: Boolean,
    ) {
        player.volume = 1f
        val finalSource = if (
            shouldUseAdaptiveDashPlayback(
                adaptiveDashSource = adaptiveDashSource,
                audioUrl = audioUrl,
                dashSegmentRequestsEnabled = dashSegmentRequestsEnabled,
            )
        ) {
            createAdaptiveDashMediaSource(adaptiveDashSource, cdnCacheKeysByUrl)
                ?: createLegacyDashMediaSource(videoUrl, audioUrl, cdnCacheKeysByUrl)
        } else {
            createLegacyDashMediaSource(videoUrl, audioUrl, cdnCacheKeysByUrl)
        }

        player.setMediaSource(finalSource)
        player.playWhenReady = playWhenReady
        if (seekTo > 0) {
            player.seekTo(seekTo)
        }
        if (shouldPreparePlayerOnLoad(playWhenReady)) {
            player.prepare()
        }
        applyPlaybackIntentAfterSourceChange(
            player = player,
            playWhenReady = playWhenReady,
        )
    }

    override fun playVideo(url: String, seekTo: Long, playWhenReady: Boolean) {
        player.volume = 1f
        val mediaItem = MediaItem.fromUri(url)
        player.setMediaItem(mediaItem)
        player.playWhenReady = playWhenReady
        if (seekTo > 0) {
            player.seekTo(seekTo)
        }
        if (shouldPreparePlayerOnLoad(playWhenReady)) {
            player.prepare()
        }
        applyPlaybackIntentAfterSourceChange(
            player = player,
            playWhenReady = playWhenReady,
        )
    }

    private fun createLegacyDashMediaSource(
        videoUrl: String,
        audioUrl: String?,
        cdnCacheKeysByUrl: Map<String, String>,
    ): MediaSource {
        val upstreamFactory = PlaybackHttpDataSourceFactory.create(
            headers = DefaultPlaybackHeaders.bilibili(),
        )
        val dataSourceFactory = buildCachedPlaybackDataSourceFactory(upstreamFactory, cdnCacheKeysByUrl)
        val mediaSourceFactory = ProgressiveMediaSource.Factory(dataSourceFactory)
        val videoSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(videoUrl))

        return if (audioUrl != null) {
            val audioSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(audioUrl))
            MergingMediaSource(videoSource, audioSource)
        } else {
            videoSource
        }
    }

    private fun createAdaptiveDashMediaSource(
        adaptiveDashSource: AdaptiveDashPlaybackSource?,
        cdnCacheKeysByUrl: Map<String, String>,
    ): MediaSource? {
        val source = adaptiveDashSource ?: return null
        val context = contextProvider() ?: return null
        val upstreamFactory = PlaybackHttpDataSourceFactory.create(
            headers = DefaultPlaybackHeaders.bilibili(),
        )
        val dataSourceFactory = DefaultDataSource.Factory(
            context,
            VideoAppPlayerBridge.buildCdnOptimizedDataSourceFactory(
                context = context,
                upstreamFactory = upstreamFactory,
                cacheKeysByUrl = cdnCacheKeysByUrl,
            ),
        )
        val mediaItem = MediaItem.Builder()
            .setUri(IN_MEMORY_DASH_MANIFEST_URI)
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()
        return DashMediaSource.Factory(
            DefaultDashChunkSource.Factory(dataSourceFactory),
            createInMemoryDashManifestDataSourceFactory(source.manifest),
        ).createMediaSource(mediaItem)
    }

    private fun buildCachedPlaybackDataSourceFactory(
        upstreamFactory: DataSource.Factory,
        cdnCacheKeysByUrl: Map<String, String> = emptyMap(),
    ): DataSource.Factory {
        val context = contextProvider() ?: return upstreamFactory
        return VideoAppPlayerBridge.buildCdnOptimizedDataSourceFactory(
            context = context,
            upstreamFactory = upstreamFactory,
            cacheKeysByUrl = cdnCacheKeysByUrl,
        )
    }
}
