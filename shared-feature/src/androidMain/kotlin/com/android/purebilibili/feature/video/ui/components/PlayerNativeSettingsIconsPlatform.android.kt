package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.R

@Composable
internal actual fun rememberPlayerNativeSettingVectorIcon(
    key: PlayerNativeSettingIconKey,
): ImageVector = when (key) {
    PlayerNativeSettingIconKey.ACTION_COUNTS -> ImageVector.vectorResource(R.drawable.ic_settings_action_counts_24)
    PlayerNativeSettingIconKey.WIDGETS -> ImageVector.vectorResource(R.drawable.ms_widgets_24)
    PlayerNativeSettingIconKey.REORDER -> ImageVector.vectorResource(R.drawable.ms_reorder_24)
}
