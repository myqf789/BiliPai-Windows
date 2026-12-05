package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun Modifier.foldableHingePaneParallax(
    side: FoldableHingePaneSide,
    enabled: Boolean = true,
    isDualPane: Boolean = true,
    hingeOrientation: com.android.purebilibili.core.util.AppHingeOrientation = com.android.purebilibili.core.util.AppHingeOrientation.Vertical,
): Modifier

@Composable
expect fun Modifier.foldableHingeDockParallax(
    enabled: Boolean = true,
): Modifier
