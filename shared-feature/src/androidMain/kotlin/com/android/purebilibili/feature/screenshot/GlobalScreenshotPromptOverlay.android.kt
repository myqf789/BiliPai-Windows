package com.android.purebilibili.feature.screenshot

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun GlobalScreenshotPromptOverlay(
    previewBitmap: Bitmap?,
    watermarkContext: AppScreenshotWatermarkContext? = null,
    busy: Boolean,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlobalScreenshotPromptOverlay(
        previewBitmap = previewBitmap?.let(::PlatformScreenshotBitmap),
        watermarkContext = watermarkContext,
        busy = busy,
        onShare = onShare,
        onSave = onSave,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}
