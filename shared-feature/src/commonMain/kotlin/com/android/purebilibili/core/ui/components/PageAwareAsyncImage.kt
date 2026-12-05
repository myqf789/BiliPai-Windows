package com.android.purebilibili.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import coil3.ImageLoader
import coil3.compose.AsyncImagePainter

/** 页面覆盖、滚动及返回时频繁切换，只使实际读取加载许可的组件失效。 */
val LocalPageImageLoadingAllowed = compositionLocalOf { true }

/**
 * Removing AsyncImage cancels its request and forgets its animated painter. Keep only the
 * decoded result for a static replay; do not change the request/cache identity on resume.
 */
@Composable
expect fun PageAwareAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    imageLoader: ImageLoader? = null,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    loadingAllowed: Boolean = LocalPageImageLoadingAllowed.current,
    dimInDarkTheme: Boolean = false,
    colorFilter: ColorFilter? = null,
    onError: ((AsyncImagePainter.State.Error) -> Unit)? = null,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
)
