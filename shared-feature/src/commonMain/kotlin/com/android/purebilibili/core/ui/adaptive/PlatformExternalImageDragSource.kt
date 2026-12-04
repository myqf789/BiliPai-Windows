package com.android.purebilibili.core.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun Modifier.platformExternalImagePathDragSource(
    filePath: String?,
    label: String,
    previewTitle: String = label,
    mimeType: String = "image/png",
    enabled: Boolean = true,
): Modifier
