package com.android.purebilibili.feature.screenshot

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun AppScreenshotRegionOverlay(
    bitmap: Bitmap,
    saving: Boolean,
    onCancel: () -> Unit,
    onSaveRegion: (AppScreenshotCropRect) -> Unit,
    modifier: Modifier = Modifier,
    instruction: String = "拖拽选择截图区域",
    showControls: Boolean = true,
    adjustableSelection: Boolean = false,
    onSelectionChanged: ((AppScreenshotCropRect?) -> Unit)? = null,
) {
    AppScreenshotRegionOverlay(
        bitmap = PlatformScreenshotBitmap(bitmap),
        saving = saving,
        onCancel = onCancel,
        onSaveRegion = onSaveRegion,
        modifier = modifier,
        instruction = instruction,
        showControls = showControls,
        adjustableSelection = adjustableSelection,
        onSelectionChanged = onSelectionChanged,
    )
}
