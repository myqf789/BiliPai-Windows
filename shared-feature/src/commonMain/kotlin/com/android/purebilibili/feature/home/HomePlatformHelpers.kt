package com.android.purebilibili.feature.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import com.android.purebilibili.core.platform.PlatformContext

/**
 * Converts [PlatformContext] to Coil 3's [coil3.PlatformContext].
 */
internal expect fun PlatformContext.toCoilPlatformContext(): coil3.PlatformContext

/**
 * Returns whether the underlying canvas supports hardware-accelerated layer blur.
 */
internal expect fun isCanvasHardwareAccelerated(canvas: Canvas): Boolean

/**
 * Applies Android stylus handwriting detection on supported platforms; no-op on desktop.
 */
internal expect fun Modifier.platformHandwritingDetector(onClick: () -> Unit): Modifier

/**
 * Resolves a local file path into a Coil 3 image model (java.io.File on JVM targets).
 */
internal expect fun localFileImageModel(path: String): Any

/**
 * Platform-safe navigation bars insets ignoring visibility on Android, and standard navigationBars elsewhere.
 */
internal expect val WindowInsets.Companion.platformNavigationBarsIgnoringVisibility: WindowInsets
    @Composable get

/**
 * Platform-safe status bars insets ignoring visibility on Android, and standard statusBars elsewhere.
 */
internal expect val WindowInsets.Companion.platformStatusBarsIgnoringVisibility: WindowInsets
    @Composable get
