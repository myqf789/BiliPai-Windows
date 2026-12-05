package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext

internal const val PLATFORM_AUTO_DISPLAY_MODE_ID = 0

internal data class PlatformDisplayModeOption(
    val modeId: Int,
    val label: String,
)

@Composable
internal expect fun ConfigureAppearanceSystemBars()

@Composable
internal expect fun rememberPlatformSupportedDisplayModes(): List<PlatformDisplayModeOption>

internal expect fun applyPlatformPreferredDisplayMode(
    context: PlatformContext,
    modeId: Int,
)

internal expect fun restartPlatformApp(context: PlatformContext)
