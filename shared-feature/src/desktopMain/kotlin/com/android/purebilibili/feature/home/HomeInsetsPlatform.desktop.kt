package com.android.purebilibili.feature.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext =
    coil3.PlatformContext.INSTANCE

internal actual fun isCanvasHardwareAccelerated(canvas: Canvas): Boolean = true

internal actual fun Modifier.platformHandwritingDetector(onClick: () -> Unit): Modifier = this

internal actual val WindowInsets.Companion.platformNavigationBarsIgnoringVisibility: WindowInsets
    @Composable
    get() = WindowInsets.navigationBars

internal actual val WindowInsets.Companion.platformStatusBarsIgnoringVisibility: WindowInsets
    @Composable
    get() = WindowInsets.statusBars
