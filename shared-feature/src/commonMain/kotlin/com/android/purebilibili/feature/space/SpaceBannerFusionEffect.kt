package com.android.purebilibili.feature.space

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal expect fun SpaceBannerFusionEffect(
    collapseFractionProvider: () -> Float,
    scrollOffsetPxProvider: () -> Float,
    maxParallaxTranslationPx: Float,
    scrollState: ScrollableState,
    modifier: Modifier = Modifier,
    fusionEnabled: Boolean = true,
    content: @Composable () -> Unit,
)
