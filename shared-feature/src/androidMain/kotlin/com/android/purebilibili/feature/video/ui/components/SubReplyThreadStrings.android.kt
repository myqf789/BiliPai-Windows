package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
internal actual fun subReplyThreadToggleLabel(
    collapsed: Boolean,
    descendantCount: Int,
): String = if (collapsed) {
    pluralStringResource(
        R.plurals.sub_reply_thread_expand,
        descendantCount,
        descendantCount,
    )
} else {
    stringResource(R.string.sub_reply_thread_collapse)
}
