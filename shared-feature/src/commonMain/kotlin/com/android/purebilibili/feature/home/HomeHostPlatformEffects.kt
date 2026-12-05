package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.android.purebilibili.core.platform.PlatformContext
import kotlin.concurrent.Volatile

enum class HomePerformanceSignal {
    TOP_PAGER,
    FEED_REFRESH,
}

object HomePerformanceHooks {
    @Volatile
    var onTrackInteraction: (@Composable (signal: HomePerformanceSignal, isActive: () -> Boolean) -> Unit)? = null
}

@Composable
internal fun TrackHomePerformanceInteraction(
    signal: HomePerformanceSignal,
    isActive: () -> Boolean,
) {
    HomePerformanceHooks.onTrackInteraction?.invoke(signal, isActive)
}

internal expect fun SemanticsPropertyReceiver.setHomeTestTagsAsResourceId(enabled: Boolean)

@Composable
internal expect fun rememberBenchmarkHomeNativePagerFlag(): Boolean?

@Composable
internal expect fun Modifier.homeReportFirstCardDrawn(
    onFirstCardDrawn: (() -> Unit)?,
): Modifier

@Composable
internal expect fun HomeHostEdgeToEdgeEffect()

@Composable
internal expect fun HomeHostSystemBarsEffect(
    context: PlatformContext,
    isTopLevelActive: Boolean,
    useDarkStatusBarIcons: Boolean,
    isLightBackground: Boolean,
)
