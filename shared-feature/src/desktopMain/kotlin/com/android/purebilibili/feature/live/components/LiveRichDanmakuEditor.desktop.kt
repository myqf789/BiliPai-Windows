package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.repository.LiveEmoticonPackage

@Composable
actual fun LiveRichDanmakuEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    replyName: String?,
    onClearReply: () -> Unit,
    packages: List<LiveEmoticonPackage>,
    showingEmoticons: Boolean,
    isSending: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val accent = AppContentColors.accent()
    val textColor = AppContentColors.primaryText()
    val hintColor = AppContentColors.secondaryText()
    LaunchedEffect(showingEmoticons, isSending) {
        if (!showingEmoticons && !isSending) {
            focusRequester.requestFocus()
        }
    }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!replyName.isNullOrBlank()) {
            AppText(
                text = "@$replyName ×",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .clickable(enabled = !isSending, onClick = onClearReply)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.text.isEmpty()) {
                AppText(
                    text = "输入弹幕内容",
                    style = MaterialTheme.typography.bodyLarge,
                    color = hintColor,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = !isSending,
                maxLines = 3,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend(value.text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                            !event.isShiftPressed
                        ) {
                            onSend(value.text)
                            true
                        } else if (event.type == KeyEventType.KeyDown &&
                            event.key == Key.Backspace &&
                            value.selection.collapsed &&
                            value.selection.start == 0 &&
                            !replyName.isNullOrBlank()
                        ) {
                            onClearReply()
                            true
                        } else {
                            false
                        }
                    },
            )
        }
    }
}
