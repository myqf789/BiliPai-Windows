package com.android.purebilibili.feature.video.ui.section

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal expect fun rememberVideoCoinOutlineIcon(): ImageVector

internal expect fun formatVideoActionStatCount(count: Long): String
