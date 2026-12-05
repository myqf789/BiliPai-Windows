package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.appIconGlyphTextStyle
import com.android.purebilibili.core.ui.components.AppText

private val PiliPlusIconFont = FontFamily(Font(R.font.piliplus_custom_icons))

@Composable
internal actual fun PiliPlusDanmakuGlyph(
    glyph: String,
    description: String,
    tint: Color,
    size: Dp,
    modifier: Modifier,
) {
    Box(
        modifier = modifier.size(size).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = glyph,
            fontFamily = PiliPlusIconFont,
            fontSize = size.value.sp,
            lineHeight = size.value.sp,
            color = tint,
            // Icon-font glyphs and the hand-drawn send glyph then share one vertical centre.
            style = appIconGlyphTextStyle(),
            tapToCopyEnabled = false,
        )
    }
}
