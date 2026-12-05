package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

internal enum class PlayerNativeSettingIconKey {
    ACTION_COUNTS,
    WIDGETS,
    REORDER,
}

@Composable
internal expect fun rememberPlayerNativeSettingVectorIcon(
    key: PlayerNativeSettingIconKey,
): ImageVector
