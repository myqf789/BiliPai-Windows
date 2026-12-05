package com.android.purebilibili.core.ui.performance

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable

@Composable
expect fun TrackScrollJank(
    scrollableState: ScrollableState,
    stateName: String,
)

@Composable
expect fun TrackJankStateValue(
    stateName: String,
    stateValue: String?,
)

@Composable
fun TrackJankStateFlag(
    stateName: String,
    isActive: Boolean,
    activeValue: String = "true",
) {
    TrackJankStateValue(
        stateName = stateName,
        stateValue = if (isActive) activeValue else null,
    )
}
