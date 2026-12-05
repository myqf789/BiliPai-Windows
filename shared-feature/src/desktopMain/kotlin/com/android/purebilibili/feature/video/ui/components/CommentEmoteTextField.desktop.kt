package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import com.android.purebilibili.core.ui.AppContentColors

@Composable
internal actual fun CommentEmoteTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    emoteUrls: Map<String, String>,
    enabled: Boolean,
    readOnly: Boolean,
    autoShowKeyboard: Boolean,
    hint: String,
    textStyle: TextStyle,
    hintColor: Color,
    cursorColor: Color,
    onBeginEditing: () -> Unit,
    modifier: Modifier,
) {
    @Suppress("UNUSED_VARIABLE")
    val ignoredEmotes = emoteUrls
    val fallbackTextColor = AppContentColors.primaryText()
    val fallbackHintColor = AppContentColors.secondaryText()
    val fallbackCursorColor = AppContentColors.accent()
    val resolvedTextColor = resolveCommentEmoteTextColor(textStyle.color, fallbackTextColor)
    val resolvedHintColor = resolveCommentEmoteTextColor(hintColor, fallbackHintColor)
    val resolvedCursorColor = resolveCommentEmoteTextColor(cursorColor, fallbackCursorColor)
    val resolvedFontSize = resolveCommentEmoteFontSize(textStyle.fontSize)
    val resolvedStyle = textStyle.copy(color = resolvedTextColor, fontSize = resolvedFontSize)
    val currentOnBeginEditing by rememberUpdatedState(onBeginEditing)
    val focusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    LaunchedEffect(autoShowKeyboard, enabled, readOnly) {
        if (autoShowKeyboard && enabled && !readOnly) {
            focusRequester.requestFocus()
        }
    }

    BasicTextField(
        value = value,
        onValueChange = { next ->
            val clamped = clampCommentEmoteSelection(
                start = next.selection.start,
                end = next.selection.end,
                textLength = next.text.length,
            )
            onValueChange(if (clamped == next.selection) next else next.copy(selection = clamped))
        },
        enabled = enabled,
        readOnly = readOnly,
        textStyle = resolvedStyle,
        cursorBrush = SolidColor(resolvedCursorColor),
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) currentOnBeginEditing() }
            .verticalScroll(scrollState),
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (value.text.isEmpty() && hint.isNotEmpty()) {
                    Text(
                        text = hint,
                        style = resolvedStyle.copy(color = resolvedHintColor),
                    )
                }
                innerTextField()
            }
        },
    )
}
