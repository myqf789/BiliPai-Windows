package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import com.android.purebilibili.data.model.response.DynamicVoteInfo

@Composable
expect fun DynamicVoteDialog(
    voteId: Long,
    dynamicId: String,
    onDismiss: () -> Unit,
    initialOptionIndex: Int? = null,
    onVoteSuccess: (DynamicVoteInfo) -> Unit = {},
)
