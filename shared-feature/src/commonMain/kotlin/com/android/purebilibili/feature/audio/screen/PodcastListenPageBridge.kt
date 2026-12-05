package com.android.purebilibili.feature.audio.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.audio.player.MusicPlayerUiState
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import kotlin.concurrent.Volatile

/**
 * Platform/app hook bridge so [PodcastListenPlayerPage] runs purely in `commonMain`
 * while `:app` can supply Media3 TextureView video rendering, turntable artwork, and liquid glass controls.
 */
object PodcastListenPageBridge {
    @Volatile
    var artworkRenderer: (@Composable (
        coverUrl: String,
        bitmap: ImageBitmap?,
        modifier: Modifier,
        shape: Shape,
        playbackSpeed: Float,
        isPlaying: Boolean,
        reduceMotion: Boolean,
        isDarkEnvironment: Boolean,
        onClick: () -> Unit,
    ) -> Unit)? = null

    @Volatile
    var videoSurfaceRenderer: (@Composable (
        isCurrentSlot: Boolean,
        isLoading: Boolean,
        onClick: () -> Unit,
        onVideoSizeChanged: (width: Int, height: Int, firstFrameRendered: Boolean) -> Unit,
        modifier: Modifier,
    ) -> Unit)? = null

    @Volatile
    var glassPlayPauseRenderer: (@Composable (
        state: MusicPlayerUiState,
        onPlayPause: () -> Unit,
        sizeDp: Int,
        glassEnabled: Boolean,
        miuixBackdrop: MiuixBackdrop?,
        liquidGlassTuning: LiquidGlassTuning,
        isDarkEnvironment: Boolean,
    ) -> Unit)? = null

    @Composable
    internal fun ArtworkSlot(
        coverUrl: String,
        bitmap: ImageBitmap?,
        modifier: Modifier,
        shape: Shape,
        playbackSpeed: Float,
        isPlaying: Boolean,
        reduceMotion: Boolean,
        isDarkEnvironment: Boolean,
        onClick: () -> Unit,
    ) {
        val custom = artworkRenderer
        if (custom != null) {
            custom(coverUrl, bitmap, modifier, shape, playbackSpeed, isPlaying, reduceMotion, isDarkEnvironment, onClick)
        } else {
            PageAwareAsyncImage(
                model = coverUrl,
                contentDescription = "专辑封面",
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    internal fun VideoSurfaceSlot(
        isCurrentSlot: Boolean,
        isLoading: Boolean,
        onClick: () -> Unit,
        onVideoSizeChanged: (width: Int, height: Int, firstFrameRendered: Boolean) -> Unit,
        modifier: Modifier,
    ) {
        val custom = videoSurfaceRenderer
        if (custom != null) {
            custom(isCurrentSlot, isLoading, onClick, onVideoSizeChanged, modifier)
        } else {
            Box(modifier = modifier)
        }
    }
}
