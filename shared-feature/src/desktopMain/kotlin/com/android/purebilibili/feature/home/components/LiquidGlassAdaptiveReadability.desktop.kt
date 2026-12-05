package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberLiquidGlassAdaptiveReadabilityState(
    enabled: Boolean,
    samplingAllowed: Boolean,
): LiquidGlassAdaptiveReadabilityState = remember { LiquidGlassAdaptiveReadabilityState() }
