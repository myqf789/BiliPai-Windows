package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.util.withBiliImageQuality
import com.android.purebilibili.feature.home.LocalHomeCardCoverLoadingAllowed
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardScrolling

@Composable
actual fun PageAwareAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier,
    imageLoader: ImageLoader?,
    contentScale: ContentScale,
    alignment: Alignment,
    loadingAllowed: Boolean,
    dimInDarkTheme: Boolean,
    colorFilter: ColorFilter?,
    onError: ((AsyncImagePainter.State.Error) -> Unit)?,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)?,
) {
    val memory = LocalPageImageMemory.current
    key(memory.generation) {
        if (memory.released) {
            Box(modifier.semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
            })
        } else {
            PageAwareAsyncImageContent(
                model, contentDescription, modifier, imageLoader, contentScale, alignment,
                loadingAllowed, dimInDarkTheme, onError, onSuccess, memory, colorFilter,
            )
        }
    }
}

@Composable
private fun PageAwareAsyncImageContent(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier,
    imageLoader: ImageLoader?,
    contentScale: ContentScale,
    alignment: Alignment,
    loadingAllowed: Boolean,
    dimInDarkTheme: Boolean,
    onError: ((AsyncImagePainter.State.Error) -> Unit)?,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)?,
    memory: PageImageMemory,
    colorFilter: ColorFilter?,
) {
    val context = LocalContext.current
    val resolvedImageLoader = imageLoader ?: context.imageLoader
    val imageSettings = LocalContentImageSettings.current
    val imageFilter = colorFilter ?: rememberContentImageDimFilter(dimInDarkTheme)
    val dataSaver by remember(context) { DataSaverState.get(context).active }
    val homeFeedImage = LocalHomeCardCoverLoadingAllowed.current != null
    val request = remember(model, dataSaver, imageSettings.listQuality, homeFeedImage, context) {
        val source = model as? ImageRequest
            ?: if (model != null) ImageRequest.Builder(context).data(model).build() else null
        source?.withBiliImageQuality(dataSaver, imageSettings.listQuality)?.let {
            if (homeFeedImage) it.newBuilder().crossfade(false).build() else it
        }
    }
    val imageKey = request?.data ?: model
    val slot = remember(memory, imageKey, request?.memoryCacheKey, request?.memoryCacheKeyExtras, resolvedImageLoader) { PageImageSlot(memory) }
    val resolvedMemoryCacheKey = remember(imageKey, request?.memoryCacheKey, request?.memoryCacheKeyExtras, resolvedImageLoader) {
        arrayOfNulls<MemoryCache.Key>(1)
    }
    DisposableEffect(slot) {
        memory.register(slot)
        onDispose { memory.unregister(slot) }
    }
    val reveal = if (homeFeedImage) {
        remember(imageKey, request?.memoryCacheKey, request?.memoryCacheKeyExtras, resolvedImageLoader) {
            HomeImageRevealState()
        }
    } else null
    val revealGate = if (homeFeedImage) com.android.purebilibili.core.ui.rememberDecorativeAnimationGate() else null
    val revealAllowed = loadingAllowed && revealGate?.active == true &&
        LocalHomeCardScrolling.current?.value != true
    if (reveal != null) {
        LaunchedEffect(reveal, reveal.pending, revealAllowed) {
            reveal.finish(revealAllowed)
        }
    }
    val revealModifier = if (reveal != null && revealGate != null) {
        revealGate.modifier.graphicsLayer { alpha = reveal.alpha }
    } else Modifier
    val retainedImage = slot.retained
    val cachedImage = remember(
        imageKey, request?.memoryCacheKey, request?.memoryCacheKeyExtras, request?.memoryCachePolicy,
        resolvedImageLoader, loadingAllowed, slot,
    ) {
        if (!loadingAllowed && request?.memoryCachePolicy?.readEnabled == true) {
            val lookupKey = resolvedMemoryCacheKey[0]
                ?: request.memoryCacheKey?.let { MemoryCache.Key(it, request.memoryCacheKeyExtras) }
            lookupKey?.let { key ->
                resolvedImageLoader.memoryCache?.get(key)?.image?.let { image ->
                    slot.hold(image, image.asPainter(context, FilterQuality.Low))
                }
            }
        } else null
    }
    val replayImage = retainedImage ?: cachedImage
    val retainedPainter = replayImage
    val keepDecodedHomeImageMounted = homeFeedImage && retainedImage?.isBitmap == true
    if (loadingAllowed || keepDecodedHomeImageMounted) {
        AsyncImage(
            model = request ?: model,
            imageLoader = resolvedImageLoader,
            contentDescription = contentDescription,
            modifier = modifier.then(revealModifier),
            contentScale = contentScale,
            colorFilter = imageFilter,
            alignment = alignment,
            transform = { state ->
                when (state) {
                    is AsyncImagePainter.State.Success -> {
                        val resource = slot.hold(state.result.image, state.painter)
                        state.copy(painter = resource, result = state.result.copy(image = resource))
                    }
                    is AsyncImagePainter.State.Loading -> state.copy(painter = retainedPainter ?: state.painter)
                    is AsyncImagePainter.State.Error -> {
                        val resource = slot.hold(state.result.image, state.painter)
                        state.copy(painter = resource, result = state.result.copy(image = resource))
                    }
                    else -> state
                }
            },
            onState = { state ->
                when (state) {
                    is AsyncImagePainter.State.Success -> {
                        val resource = state.result.image as ReleasablePageImage
                        resolvedMemoryCacheKey[0] = state.result.memoryCacheKey
                        resource.image?.let { image ->
                            reveal?.onSuccess(state.result.dataSource, revealAllowed)
                            slot.retain(resource)
                            onSuccess?.invoke(state.copy(result = state.result.copy(image = image)))
                        }
                    }
                    is AsyncImagePainter.State.Error -> {
                        val resource = state.result.image as ReleasablePageImage
                        if (slot.active) onError?.invoke(state.copy(result = state.result.copy(image = resource.image)))
                    }
                    else -> Unit
                }
            },
        )
    } else {
        SideEffect {
            replayImage?.stopAnimation()
        }
        if (retainedPainter != null) {
            Image(
                painter = retainedPainter,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                colorFilter = imageFilter,
                alignment = alignment,
            )
        } else {
            Box(modifier.semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
            })
        }
    }
}
