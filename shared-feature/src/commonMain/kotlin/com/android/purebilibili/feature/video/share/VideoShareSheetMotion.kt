package com.android.purebilibili.feature.video.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppModalPresentation

internal fun videoSharePresentation(isLandscape: Boolean): AppModalPresentation? =
    if (isLandscape) AppModalPresentation.SideSheet else null

@Composable
internal fun isLandscapeVideoShare(): Boolean {
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    val widthDp = with(density) { size.width.toDp() }
    return size.width > size.height && widthDp >= 600.dp
}
