package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.isSpecified

internal fun resolveCommentEmoteTextColor(
    styleColor: Color,
    fallbackColor: Color,
): Color = if (styleColor.isSpecified) styleColor else fallbackColor

internal fun resolveCommentEmoteFontSize(
    fontSize: TextUnit,
    fallbackSize: TextUnit = 16.sp,
): TextUnit = if (fontSize.isSpecified) fontSize else fallbackSize

internal fun clampCommentEmoteSelection(
    start: Int,
    end: Int,
    textLength: Int,
): TextRange {
    val maxOffset = textLength.coerceAtLeast(0)
    return TextRange(start.coerceIn(0, maxOffset), end.coerceIn(0, maxOffset))
}

/** Image spans replace only the drawing: the editable buffer, clipboard and draft retain [doge]. */
@Composable
internal expect fun CommentEmoteTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    emoteUrls: Map<String, String>,
    enabled: Boolean,
    readOnly: Boolean,
    autoShowKeyboard: Boolean = false,
    hint: String,
    textStyle: TextStyle,
    hintColor: Color,
    cursorColor: Color,
    onBeginEditing: () -> Unit,
    modifier: Modifier = Modifier,
)
