package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun rememberHomeCoverPreloadDeviceProfile(): HomeCoverPreloadDeviceProfile {
    val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
    return remember(maxHeapMb) {
        HomeCoverPreloadDeviceProfile(
            isLowRamDevice = maxHeapMb in 1L..256L,
            isMeteredNetwork = false,
        )
    }
}
