package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private val VideoOnlineCountIconSize = 12.dp
private val VideoOnlineCountIconSpacing = 3.dp
val VideoOnlineCountLeadingWidth = VideoOnlineCountIconSize + VideoOnlineCountIconSpacing

private val VideoOnlineCountUsersVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "VideoOnlineCount.Users",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 256f,
        viewportHeight = 256f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M117.25,157.92a60,60,0,1,0-66.5,0A95.83,95.83,0,0,0,3.53,195.63a8,8,0,1,0,13.4,8.74,80,80,0,0,1,134.14,0,8,8,0,0,0,13.4-8.74A95.83,95.83,0,0,0,117.25,157.92ZM40,108a44,44,0,1,1,44,44A44.05,44.05,0,0,1,40,108Zm210.14,98.7a8,8,0,0,1-11.07-2.33A79.83,79.83,0,0,0,172,168a8,8,0,0,1,0-16,44,44,0,1,0-16.34-84.87,8,8,0,1,1-5.94-14.85,60,60,0,0,1,55.53,105.64,95.83,95.83,0,0,1,47.22,37.71A8,8,0,0,1,250.14,206.7Z"
            ),
            fill = SolidColor(Color.Black),
        )
    }.build()
}

@Composable
fun videoOnlineCountIcon(): ImageVector = VideoOnlineCountUsersVector

@Composable
fun VideoOnlineCountLabel(
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(VideoOnlineCountIconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = videoOnlineCountIcon(),
            contentDescription = null,
            modifier = Modifier.size(VideoOnlineCountIconSize),
            tint = color,
        )
        content()
    }
}
