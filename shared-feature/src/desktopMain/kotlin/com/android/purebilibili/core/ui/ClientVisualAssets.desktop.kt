package com.android.purebilibili.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.android.purebilibili.core.ui.components.AppIcon

actual val ClientDigitalIdFont: FontFamily = FontFamily.Monospace

@Composable
actual fun rememberClientDigitalIdFont(): FontFamily = FontFamily.Monospace

@Composable
actual fun ClientAiSummaryIcon(
    modifier: Modifier,
    description: String?,
) {
    AppIcon(
        imageVector = Icons.Outlined.AutoAwesome,
        contentDescription = description,
        modifier = modifier,
    )
}

@Composable
actual fun ClientDanmakuActionIcon(
    glyph: ClientDanmakuGlyph,
    tint: Color,
    modifier: Modifier,
) {
    val icon = when (glyph) {
        ClientDanmakuGlyph.LIKE -> Icons.Outlined.ThumbUp
        ClientDanmakuGlyph.LIKED -> Icons.Filled.ThumbUp
        ClientDanmakuGlyph.COPY -> Icons.Outlined.ContentCopy
        ClientDanmakuGlyph.RECALL -> Icons.AutoMirrored.Outlined.Undo
        ClientDanmakuGlyph.REPORT -> Icons.Outlined.Flag
    }
    AppIcon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}
