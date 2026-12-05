package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement

val VerticalPhoneDockEdgePadding = 8.dp
val VerticalPhoneDockCompactSize = 52.dp
internal val SideDockPlaybackBottomSpacing = 4.dp

internal data class SideDockSearchAnchor(val centerXInRootPx: Float, val diameterPx: Int)

internal val LocalSideDockSearchAnchor = staticCompositionLocalOf<MutableState<SideDockSearchAnchor?>?> { null }

fun resolveVerticalPhoneDockWidth(labelMode: Int): Dp =
    if (shouldShowBottomBarText(normalizeBottomBarLabelMode(labelMode))) 64.dp else 56.dp

data class VerticalPhoneDockSpace(val placement: PhoneDockPlacement, val width: Dp)

val LocalVerticalPhoneDockSpace = staticCompositionLocalOf<VerticalPhoneDockSpace?> { null }

@Composable
fun verticalPhoneDockProtectedEdges(): WindowInsets =
    WindowInsets.safeDrawing.union(WindowInsets.systemGestures)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
