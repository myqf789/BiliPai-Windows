package com.android.purebilibili.core.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun Modifier.platformExternalImagePathDragSource(
    filePath: String?,
    label: String,
    previewTitle: String,
    mimeType: String,
    enabled: Boolean,
): Modifier = this
