package com.android.purebilibili.core.ui.wallpaper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import kotlin.concurrent.Volatile
import kotlin.math.min

data class WallpaperVideoRenderRequest(
    val uri: String,
    val modifier: Modifier,
    val eligible: Boolean,
    val playbackPriority: Int,
    val useZoomResizeMode: Boolean,
    val coordinator: WallpaperPlaybackCoordinator?,
    val lease: Any,
    val onSourceSize: (IntSize) -> Unit,
    val onLoadState: (WallpaperMediaLoadState) -> Unit,
)

/**
 * Decouples `:shared-feature`'s [WallpaperMedia] from `:app`'s ExoPlayer / `R.layout.wallpaper_video`
 * and desktop `libmpv` video wallpaper hosts.
 */
object WallpaperMediaHooks {
    @Volatile
    var renderVideoWallpaper: (@Composable (WallpaperVideoRenderRequest) -> Unit)? = null
}

/** Images and video wallpapers use the same crop geometry when a transform is supplied. */
@Composable
expect fun WallpaperMedia(
    uri: String,
    modifier: Modifier = Modifier,
    imageModel: Any = uri,
    alignment: Alignment = Alignment.Center,
    playbackEnabled: Boolean = true,
    video: Boolean = isVideoWallpaper(uri),
    transformProvider: (() -> WallpaperTransform)? = null,
    playbackPriority: Int = 0,
    onLoadState: (WallpaperMediaLoadState) -> Unit = {},
    onSourceSize: (IntSize) -> Unit = {},
)

@Composable
internal fun WallpaperMediaViewport(
    modifier: Modifier,
    sourceSize: State<IntSize>,
    transformProvider: (() -> WallpaperTransform)?,
    content: @Composable (Modifier) -> Unit,
) {
    if (transformProvider == null) {
        content(modifier)
    } else {
        // Fit the full source inside a viewport-sized child, then transform its layer to
        // the shared crop rect. All gesture/state reads stay in the layer phase.
        Box(modifier = modifier.clipToBounds()) {
            content(
                Modifier.fillMaxSize().graphicsLayer {
                    val source = sourceSize.value
                    val width = size.width.coerceAtLeast(1f)
                    val height = size.height.coerceAtLeast(1f)
                    val sw = source.width.takeIf { it > 0 }?.toFloat() ?: width
                    val sh = source.height.takeIf { it > 0 }?.toFloat() ?: height
                    val fitScale = min(width / sw, height / sh)
                    val crop = resolveWallpaperCropGeometry(width, height, sw, sh, transformProvider())
                    val layerScale = crop.width / (sw * fitScale)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = layerScale
                    scaleY = layerScale
                    translationX = crop.left - (width - sw * fitScale) * layerScale / 2f
                    translationY = crop.top - (height - sh * fitScale) * layerScale / 2f
                },
            )
        }
    }
}
