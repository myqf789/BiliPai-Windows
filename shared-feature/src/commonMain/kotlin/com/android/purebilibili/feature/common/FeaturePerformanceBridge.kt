package com.android.purebilibili.feature.common

import androidx.compose.runtime.Composable
import kotlin.concurrent.Volatile

/**
 * Decouples `:shared-feature` screens and ViewModels (`Search`, `Space`) from Android-only
 * `core.performance.PerformanceCapture` / `PerformanceScreenProbe` in `:app`.
 */
object FeaturePerformanceBridge {
    @Volatile
    var onRecordDataEvent: (screen: String, action: String) -> Unit = { _, _ -> }

    @Volatile
    var onScreenProbe: (@Composable (screen: String) -> Unit)? = null
}

@Composable
fun FeaturePerformanceScreenProbe(screen: String) {
    FeaturePerformanceBridge.onScreenProbe?.invoke(screen)
}
