package com.android.purebilibili.feature.video.ui.section

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.R
import com.android.purebilibili.core.util.FormatUtils

@Composable
internal actual fun rememberVideoCoinOutlineIcon(): ImageVector =
    ImageVector.vectorResource(R.drawable.ic_video_detail_coin_outline_24)

internal actual fun formatVideoActionStatCount(count: Long): String =
    FormatUtils.formatStat(count)
