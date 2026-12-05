package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

@Composable
internal expect fun PiliPlusDanmakuGlyph(
    glyph: String,
    description: String,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
)
