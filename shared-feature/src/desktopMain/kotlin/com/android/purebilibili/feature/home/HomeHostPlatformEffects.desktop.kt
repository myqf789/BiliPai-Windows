package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun SemanticsPropertyReceiver.setHomeTestTagsAsResourceId(enabled: Boolean) = Unit

@Composable
internal actual fun rememberBenchmarkHomeNativePagerFlag(): Boolean? = null

@Composable
internal actual fun Modifier.homeReportFirstCardDrawn(
    onFirstCardDrawn: (() -> Unit)?,
): Modifier = remember(onFirstCardDrawn) {
    if (onFirstCardDrawn == null) {
        Modifier
    } else {
        var dispatched = false
        Modifier.drawWithContent {
            drawContent()
            if (!dispatched) {
                dispatched = true
                onFirstCardDrawn()
            }
        }
    }
}

@Composable
internal actual fun HomeHostEdgeToEdgeEffect() = Unit

@Composable
internal actual fun HomeHostSystemBarsEffect(
    context: PlatformContext,
    isTopLevelActive: Boolean,
    useDarkStatusBarIcons: Boolean,
    isLightBackground: Boolean,
) = Unit
