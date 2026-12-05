package com.android.purebilibili.feature.live.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import com.android.purebilibili.data.repository.LiveEmoticonPackage

@Composable
expect fun LiveRichDanmakuEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    replyName: String?,
    onClearReply: () -> Unit,
    packages: List<LiveEmoticonPackage>,
    showingEmoticons: Boolean,
    isSending: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
)
