package com.android.purebilibili.feature.share

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.common.RasterPixelBuffer

data class RenderedSharePage(
    val path: String,
    val aspectRatio: Float = 1f,
)

expect suspend fun renderShareImages(
    context: PlatformContext,
    document: ShareImageDocument,
    footer: Boolean,
    isDarkTheme: Boolean = false,
): List<RenderedSharePage>

expect suspend fun saveShareImagePages(
    context: PlatformContext,
    pages: List<RenderedSharePage>,
): Boolean

expect suspend fun shareRenderedSharePages(
    context: PlatformContext,
    pages: List<RenderedSharePage>,
): Boolean

suspend fun saveShareImageDocument(
    context: PlatformContext,
    document: ShareImageDocument,
): Boolean {
    val pages = renderShareImages(context, document, footer = true)
    if (pages.isEmpty()) return false
    return saveShareImagePages(context, pages)
}

expect suspend fun cacheCapturedShareBuffer(
    context: PlatformContext,
    buffer: RasterPixelBuffer,
): RenderedSharePage
