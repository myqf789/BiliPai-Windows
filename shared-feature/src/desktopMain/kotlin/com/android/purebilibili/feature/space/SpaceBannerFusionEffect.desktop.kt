package com.android.purebilibili.feature.space

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun SpaceBannerFusionEffect(
    collapseFractionProvider: () -> Float,
    scrollOffsetPxProvider: () -> Float,
    maxParallaxTranslationPx: Float,
    scrollState: ScrollableState,
    modifier: Modifier,
    fusionEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
    }
}
