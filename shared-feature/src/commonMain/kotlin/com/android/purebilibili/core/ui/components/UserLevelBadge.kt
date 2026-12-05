package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel

enum class UserLevelBadgeAsset(val drawableName: String) {
    LEVEL_0("lv0"),
    LEVEL_1("lv1"),
    LEVEL_2("lv2"),
    LEVEL_3("lv3"),
    LEVEL_4("lv4"),
    LEVEL_5("lv5"),
    LEVEL_6("lv6"),
    LEVEL_6_SENIOR("lv6_s"),
}

fun resolveUserLevelBadgeAsset(
    level: Int,
    isSeniorMember: Boolean,
): UserLevelBadgeAsset? {
    return when {
        isSeniorMember && level == 6 -> UserLevelBadgeAsset.LEVEL_6_SENIOR
        level == 0 -> UserLevelBadgeAsset.LEVEL_0
        level == 1 -> UserLevelBadgeAsset.LEVEL_1
        level == 2 -> UserLevelBadgeAsset.LEVEL_2
        level == 3 -> UserLevelBadgeAsset.LEVEL_3
        level == 4 -> UserLevelBadgeAsset.LEVEL_4
        level == 5 -> UserLevelBadgeAsset.LEVEL_5
        level == 6 -> UserLevelBadgeAsset.LEVEL_6
        else -> null
    }
}

@Composable
expect fun UserLevelBadge(
    level: Int,
    isSeniorMember: Boolean = false,
    modifier: Modifier = Modifier,
    height: Dp = 11.dp,
)

@Composable
fun LegacyUserLevelBadge(
    level: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    label: String = "LV$level",
) {
    Box(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Tag))
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(containerColor, containerColor),
                ),
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
    }
}
