package com.android.purebilibili.feature.video.ui.section

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.util.FormatUtils

@Composable
internal actual fun rememberVideoCoinOutlineIcon(): ImageVector =
    Icons.Outlined.Toll

internal actual fun formatVideoActionStatCount(count: Long): String =
    FormatUtils.formatStat(count)
