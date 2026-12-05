package com.android.purebilibili.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.BiliPaiIconColorSettings
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppText

@Composable
expect internal fun BiliPaiIconLiveColorEditor(
    onApply: (colors: BiliPaiIconColorSettings, appPrimaryColor: Int) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
internal fun IconMatchStatusBadge(
    exact: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (exact) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    }
    val textColor = if (exact) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        AppContentColors.secondaryText()
    }
    Box(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Pill))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        AppText(
            text = rememberFeatureString(if (exact) "icon_live_color_exact_badge" else "icon_live_color_approx_badge"),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}
