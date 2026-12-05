package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext as CoilPlatformContext
import coil3.request.ImageRequest
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.store.DataSaverState
import com.android.purebilibili.core.util.BiliImageQualityPolicy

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
    if (!loadingAllowed) {
        Box(modifier.semantics {
            if (contentDescription != null) this.contentDescription = contentDescription
        })
        return
    }
    val platformContext = LocalPlatformContext.current
    val coilContext = CoilPlatformContext.current
    val resolvedImageLoader = imageLoader ?: SingletonImageLoader.get(coilContext)
    val imageSettings = LocalContentImageSettings.current
    val imageFilter = colorFilter ?: rememberContentImageDimFilter(dimInDarkTheme)
    val dataSaver by remember(platformContext) { DataSaverState.get(platformContext).active }
    val resolvedModel = remember(model, dataSaver, imageSettings.listQuality, coilContext) {
        val normalizedQuality = ContentDisplayPreferences.normalizeQuality(imageSettings.listQuality)
        val selectedQuality = if (dataSaver) {
            BiliImageQualityPolicy.DATA_SAVER_QUALITY
        } else {
            normalizedQuality.takeIf { it > 0 } ?: BiliImageQualityPolicy.HIGH_QUALITY
        }
        when (model) {
            is String -> {
                val url = BiliImageQualityPolicy.resolveUrlWithMetadata(model, selectedQuality, null).url
                ImageRequest.Builder(coilContext).data(url).build()
            }
            is ImageRequest -> {
                val rawUrl = model.data as? String
                if (rawUrl != null) {
                    val url = BiliImageQualityPolicy.resolveUrlWithMetadata(rawUrl, selectedQuality, null).url
                    if (url != rawUrl) model.newBuilder().data(url).build() else model
                } else {
                    model
                }
            }
            else -> model
        }
    }
    AsyncImage(
        model = resolvedModel,
        imageLoader = resolvedImageLoader,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        colorFilter = imageFilter,
        alignment = alignment,
        onError = onError,
        onSuccess = onSuccess,
    )
}
