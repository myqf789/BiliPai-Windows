package com.android.purebilibili.core.ui.performance

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable

@Composable
expect fun TrackScrollJank(
    scrollableState: ScrollableState,
    stateName: String,
)
