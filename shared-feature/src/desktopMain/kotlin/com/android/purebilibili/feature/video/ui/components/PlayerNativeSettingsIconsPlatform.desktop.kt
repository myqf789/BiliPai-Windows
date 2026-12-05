package com.android.purebilibili.feature.video.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal actual fun rememberPlayerNativeSettingVectorIcon(
    key: PlayerNativeSettingIconKey,
): ImageVector = when (key) {
    PlayerNativeSettingIconKey.ACTION_COUNTS -> Icons.Outlined.ThumbUp
    PlayerNativeSettingIconKey.WIDGETS -> Icons.Filled.Widgets
    PlayerNativeSettingIconKey.REORDER -> Icons.Outlined.FormatListBulleted
}
