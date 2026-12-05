package com.android.purebilibili.core.ui.foldable

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.util.AppHingeOrientation

@Composable
actual fun Modifier.foldableHingePaneParallax(
    side: FoldableHingePaneSide,
    enabled: Boolean,
    isDualPane: Boolean,
    hingeOrientation: AppHingeOrientation,
): Modifier = this

@Composable
actual fun Modifier.foldableHingeDockParallax(
    enabled: Boolean,
): Modifier = this
