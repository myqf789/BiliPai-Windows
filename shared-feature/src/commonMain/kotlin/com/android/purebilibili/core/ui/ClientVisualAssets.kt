package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class ClientDanmakuGlyph(val character: String) {
    LIKE("\uE80F"),
    LIKED("\uE810"),
    COPY("\uE80E"),
    RECALL("\uE811"),
    REPORT("\uE80D"),
}

expect val ClientDigitalIdFont: FontFamily

@Composable
expect fun rememberClientDigitalIdFont(): FontFamily

@Composable
expect fun ClientAiSummaryIcon(
    modifier: Modifier = Modifier,
    description: String? = null,
)

@Composable
expect fun ClientDanmakuActionIcon(
    glyph: ClientDanmakuGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
)
