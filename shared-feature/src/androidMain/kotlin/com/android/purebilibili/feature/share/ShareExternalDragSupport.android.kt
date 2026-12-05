package com.android.purebilibili.feature.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.touchLongPressExternalTextDragSource

@Composable
internal actual fun Modifier.shareExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String,
): Modifier = adaptiveExternalTextDragSource(
    label = label,
    textProvider = textProvider,
    previewTitleProvider = previewTitleProvider,
)

@Composable
internal actual fun Modifier.shareLongPressExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String,
): Modifier = touchLongPressExternalTextDragSource(
    label = label,
    textProvider = textProvider,
    previewTitleProvider = previewTitleProvider,
)
