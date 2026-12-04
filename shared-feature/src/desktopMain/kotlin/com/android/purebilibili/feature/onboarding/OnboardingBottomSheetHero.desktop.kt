package com.android.purebilibili.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppIcon

@Composable
actual fun OnboardingHeroVisual(
    pageIndex: Int,
    accentColor: Color,
    modifier: Modifier,
) {
    val icon = when (pageIndex) {
        0 -> Icons.Outlined.AutoAwesome
        1 -> Icons.Outlined.Palette
        else -> Icons.Outlined.PlayCircle
    }
    Box(
        modifier = modifier
            .size(96.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(48.dp),
        )
    }
}
