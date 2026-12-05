package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable

internal data class HomeCoverPreloadDeviceProfile(
    val isLowRamDevice: Boolean = false,
    val isMeteredNetwork: Boolean = false,
)

@Composable
internal expect fun rememberHomeCoverPreloadDeviceProfile(): HomeCoverPreloadDeviceProfile
