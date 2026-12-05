package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.window.DialogProperties
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.screenshot.PlatformScreenshotBitmap

internal expect fun PlatformContext.asCoilPlatformContext(): coil3.PlatformContext

internal expect fun dynamicLocalFileImageModel(path: String): Any

internal expect fun createDynamicFullScreenDialogProperties(): DialogProperties

internal expect fun defaultDynamicCoilImageLoader(context: PlatformContext): ImageLoader

internal expect fun resolveImagePreviewImageLoader(
    context: PlatformContext,
    publicContent: Boolean,
): ImageLoader

internal expect fun ImageRequest.Builder.applyDynamicOriginalImagePolicy(): ImageRequest.Builder

internal expect fun ImageRequest.applyDynamicQualityPolicy(
    dataSaver: Boolean,
    listQuality: Int,
    targetWidthPx: Int? = null,
): ImageRequest

@Composable
internal expect fun rememberDynamicPiliTvPlayPainter(): Painter

internal expect fun openDynamicInAppUri(context: PlatformContext, url: String): Boolean

internal expect fun openDynamicExternalUrl(
    context: PlatformContext,
    url: String,
    uriHandler: UriHandler,
)

internal expect fun launchSystemTextTranslation(context: PlatformContext, text: String): Boolean

internal expect suspend fun loadDynamicCropBitmap(
    context: PlatformContext,
    source: String,
): PlatformScreenshotBitmap?

internal expect suspend fun saveCroppedDynamicBitmapToTempUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
): String

@Composable
internal expect fun ImagePreviewDialogWindowEffect(
    isDismissing: Boolean,
    targetColorMode: Int,
)

expect suspend fun shareImageFromPreview(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean = false,
): Boolean

expect suspend fun saveImageToGallery(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean = false,
): Boolean

expect suspend fun saveMotionPhotoToGallery(
    context: PlatformContext,
    imageUrl: String,
    videoUrl: String,
): Boolean

expect suspend fun saveLivePhotoVideoToGallery(
    context: PlatformContext,
    videoUrl: String,
): Boolean
