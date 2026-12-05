package com.android.purebilibili.feature.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal fun buildShareDragText(
    url: String,
    title: String = "",
): String? {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return null
    val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(120)
    return if (cleanTitle.isEmpty()) cleanUrl else "$cleanTitle $cleanUrl"
}

@Composable
internal expect fun Modifier.shareExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
): Modifier

@Composable
internal expect fun Modifier.shareLongPressExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String = { label },
): Modifier
