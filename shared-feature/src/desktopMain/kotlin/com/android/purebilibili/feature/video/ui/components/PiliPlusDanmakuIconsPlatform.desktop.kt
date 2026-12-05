package com.android.purebilibili.feature.video.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import com.android.purebilibili.core.ui.components.AppIcon

@Composable
internal actual fun PiliPlusDanmakuGlyph(
    glyph: String,
    description: String,
    tint: Color,
    size: Dp,
    modifier: Modifier,
) {
    val icon = when (glyph) {
        "\uE804" -> Icons.Outlined.Settings
        "\uE805" -> Icons.Outlined.ClosedCaptionOff
        "\uE806" -> Icons.Outlined.Subtitles
        else -> Icons.Outlined.Settings
    }
    AppIcon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = modifier.size(size),
    )
}
