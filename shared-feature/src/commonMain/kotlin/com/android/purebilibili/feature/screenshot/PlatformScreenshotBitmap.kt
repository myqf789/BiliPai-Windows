package com.android.purebilibili.feature.screenshot

import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformContext

/** Platform-native bitmap wrapper (`android.graphics.Bitmap` on Android, `BufferedImage` on Desktop). */
expect class PlatformScreenshotBitmap {
    val width: Int
    val height: Int
    fun toComposeImageBitmap(): ImageBitmap
    fun recycle()
}

expect fun cropAppScreenshotBitmap(
    bitmap: PlatformScreenshotBitmap,
    cropRect: AppScreenshotCropRect,
): PlatformScreenshotBitmap?

expect suspend fun captureCurrentAppWindow(context: PlatformContext): PlatformScreenshotBitmap?

expect suspend fun captureAndSaveAppScreenshot(
    context: PlatformContext,
    timestampMs: Long = com.android.purebilibili.core.platform.currentEpochMillis(),
): AppScreenshotResult

expect suspend fun captureAndSaveAppScreenshotImage(
    context: PlatformContext,
    timestampMs: Long = com.android.purebilibili.core.platform.currentEpochMillis(),
    includeBrandWatermark: Boolean = false,
    isDarkTheme: Boolean = false,
    watermarkContext: AppScreenshotWatermarkContext? = null,
): AppScreenshotSavedImage

expect suspend fun saveAppScreenshotBitmapToGallery(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String = buildAppScreenshotFileName(),
): Boolean

expect suspend fun saveAppScreenshotBitmapToGalleryUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String = buildAppScreenshotFileName(),
): String?

expect fun shareAppScreenshot(context: PlatformContext, savedPathOrUri: String): Boolean

expect suspend fun composeAppScreenshotWithTopWatermark(
    context: PlatformContext,
    source: PlatformScreenshotBitmap,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext? = null,
): PlatformScreenshotBitmap

expect suspend fun cacheWatermarkedScreenshotForShare(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    timestampMs: Long = com.android.purebilibili.core.platform.currentEpochMillis(),
): String?

expect fun renderAppIconScreenshotBitmap(context: PlatformContext, sizePx: Int): PlatformScreenshotBitmap?

data class AppScreenshotSavedImage(
    val result: AppScreenshotResult,
    val uri: String? = null,
)
