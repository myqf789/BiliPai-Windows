package com.android.purebilibili.core.ui.wallpaper

import android.graphics.drawable.Animatable
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil3.asDrawable
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun WallpaperMedia(
    uri: String,
    modifier: Modifier,
    imageModel: Any,
    alignment: Alignment,
    playbackEnabled: Boolean,
    video: Boolean,
    transformProvider: (() -> WallpaperTransform)?,
    playbackPriority: Int,
    onLoadState: (WallpaperMediaLoadState) -> Unit,
    onSourceSize: (IntSize) -> Unit,
) {
    val context = LocalContext.current
    val coordinator = LocalWallpaperPlaybackCoordinator.current
    val lease = remember(uri) { Any() }
    val playbackGate = rememberDecorativeAnimationGate(respectComponentMotion = false)
    val eligible = playbackEnabled && playbackGate.active
    val sourceSize = remember(uri) { mutableStateOf(IntSize.Zero) }
    var loadState by remember(uri) { mutableStateOf(WallpaperMediaLoadState.LOADING) }
    val latestLoadCallback by rememberUpdatedState(onLoadState)
    val latestSizeCallback by rememberUpdatedState(onSourceSize)
    LaunchedEffect(uri, loadState) { latestLoadCallback(loadState) }
    LaunchedEffect(uri, sourceSize.value) { latestSizeCallback(sourceSize.value) }
    val resolvedVideo by key(uri, video) {
        produceState<Boolean?>(initialValue = if (video) true else if (uri.startsWith("content:")) null else false) {
            value = video || withContext(Dispatchers.IO) {
                if (uri.startsWith("content:")) {
                    runCatching { context.contentResolver.getType(Uri.parse(uri))?.startsWith("video/") == true }
                        .getOrDefault(false)
                } else false
            }
        }
    }
    val media: @Composable (Modifier) -> Unit = { mediaModifier ->
        when (resolvedVideo) {
            null -> Box(mediaModifier)
            true -> {
                val videoRenderer = WallpaperMediaHooks.renderVideoWallpaper
                if (videoRenderer != null) {
                    videoRenderer(
                        WallpaperVideoRenderRequest(
                            uri = uri,
                            modifier = mediaModifier,
                            eligible = eligible,
                            playbackPriority = playbackPriority,
                            useZoomResizeMode = transformProvider == null,
                            coordinator = coordinator,
                            lease = lease,
                            onSourceSize = { sourceSize.value = it },
                            onLoadState = { loadState = it },
                        ),
                    )
                } else {
                    Box(mediaModifier)
                }
            }
            false -> {
                var animation by remember(uri) { mutableStateOf<Animatable?>(null) }
                DisposableEffect(coordinator, animation, lease, eligible, playbackPriority) {
                    val current = animation
                    if (current != null && eligible && coordinator != null) {
                        coordinator.acquire(lease, playbackPriority) { if (it) current.start() else current.stop() }
                    } else if (eligible) {
                        current?.start()
                    } else {
                        current?.stop()
                    }
                    onDispose {
                        coordinator?.release(lease)
                        current?.stop()
                    }
                }
                AsyncImage(
                    model = imageModel,
                    contentDescription = null,
                    contentScale = if (transformProvider == null) ContentScale.Crop else ContentScale.Fit,
                    alignment = if (transformProvider == null) alignment else Alignment.Center,
                    modifier = mediaModifier,
                    onSuccess = {
                        sourceSize.value = IntSize(it.result.image.width, it.result.image.height)
                        val drawable = it.result.image.asDrawable(context.resources) as? Animatable
                        drawable?.stop()
                        animation = drawable
                        loadState = WallpaperMediaLoadState.READY
                    },
                    onError = { loadState = WallpaperMediaLoadState.ERROR },
                )
            }
        }
    }
    WallpaperMediaViewport(
        modifier = modifier.then(playbackGate.modifier),
        sourceSize = sourceSize,
        transformProvider = transformProvider,
        content = media,
    )
}
