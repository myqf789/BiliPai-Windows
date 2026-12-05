package com.android.purebilibili.core.ui.performance

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable

@Composable
actual fun TrackScrollJank(
    scrollableState: ScrollableState,
    stateName: String,
) = Unit

@Composable
actual fun TrackJankStateValue(
    stateName: String,
    stateValue: String?,
) = Unit
