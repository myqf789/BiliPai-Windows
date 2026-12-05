package com.android.purebilibili.feature.live

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.ui.transition.LocalVideoCardSourceTrackingEnabled

@Composable
internal actual fun isLiveVideoCardSourceTrackingEnabled(): Boolean =
    LocalVideoCardSourceTrackingEnabled.current
