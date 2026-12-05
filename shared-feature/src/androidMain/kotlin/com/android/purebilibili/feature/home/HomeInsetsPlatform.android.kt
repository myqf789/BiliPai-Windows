package com.android.purebilibili.feature.home

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.text.handwriting.handwritingDetector
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext = this

internal actual fun isCanvasHardwareAccelerated(canvas: Canvas): Boolean =
    canvas.nativeCanvas.isHardwareAccelerated

internal actual fun Modifier.platformHandwritingDetector(onClick: () -> Unit): Modifier =
    handwritingDetector { onClick() }

internal actual val WindowInsets.Companion.platformNavigationBarsIgnoringVisibility: WindowInsets
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    get() = WindowInsets.navigationBarsIgnoringVisibility

internal actual val WindowInsets.Companion.platformStatusBarsIgnoringVisibility: WindowInsets
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    get() = WindowInsets.statusBarsIgnoringVisibility
