package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel

@Composable
actual fun UserLevelBadge(
    level: Int,
    isSeniorMember: Boolean,
    modifier: Modifier,
    height: Dp,
) {
    val asset = resolveUserLevelBadgeAsset(level = level, isSeniorMember = isSeniorMember)
    val bgColor = when (asset) {
        UserLevelBadgeAsset.LEVEL_0 -> Color(0xFFBFBFBF)
        UserLevelBadgeAsset.LEVEL_1 -> Color(0xFFBFBFBF)
        UserLevelBadgeAsset.LEVEL_2 -> Color(0xFF95DDB2)
        UserLevelBadgeAsset.LEVEL_3 -> Color(0xFF92D1E5)
        UserLevelBadgeAsset.LEVEL_4 -> Color(0xFFFFB37C)
        UserLevelBadgeAsset.LEVEL_5 -> Color(0xFFFF6C00)
        UserLevelBadgeAsset.LEVEL_6 -> Color(0xFFFF0000)
        UserLevelBadgeAsset.LEVEL_6_SENIOR -> Color(0xFFFF5E88)
        null -> Color(0xFF8C8C8C)
    }
    val label = if (asset == UserLevelBadgeAsset.LEVEL_6_SENIOR) "LV6⚡" else "LV$level"
    val fontSize = (height.value * 0.72f).coerceIn(8f, 12f).sp
    Box(
        modifier = modifier
            .height(height.coerceAtLeast(13.dp))
            .clip(AppShapes.container(ContainerLevel.Tag))
            .background(bgColor)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}
