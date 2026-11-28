package com.android.purebilibili.core.util

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.window.layout.WindowMetricsCalculator
import com.android.purebilibili.core.platform.PlatformContext

@Suppress("DEPRECATION")
fun Activity.resolveAppDisplayContext(
    configuration: Configuration = resources.configuration,
    hasCurrentFoldingFeature: Boolean = false,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
): AppDisplayContext {
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    val maximumBounds = runCatching {
        WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(this).bounds
    }.getOrNull()
    val currentDisplay = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
        else windowManager.defaultDisplay
    }.getOrNull()
    val displayMode = runCatching { currentDisplay?.mode }.getOrNull()
    val hasHingeAngleSensor = hasFoldableHingeAngleSensor()

    return resolveAppDisplayContext(
        AppDisplayContextInput(
            currentWindowWidthDp = configuration.screenWidthDp,
            currentWindowHeightDp = configuration.screenHeightDp,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp,
            maximumWindowWidthDp = maximumBounds?.let { (it.width() / density).toInt() },
            maximumWindowHeightDp = maximumBounds?.let { (it.height() / density).toInt() },
            configurationOrientation = configuration.orientation,
            displayRotation = currentDisplay?.rotation,
            displayModeWidthPx = displayMode?.physicalWidth,
            displayModeHeightPx = displayMode?.physicalHeight,
            hasCurrentFoldingFeature = hasCurrentFoldingFeature,
            hasHingeAngleSensor = hasHingeAngleSensor,
            isInMultiWindowMode = isInMultiWindowMode,
            foldPosture = foldPosture,
        )
    )
}

fun Context.hasFoldableHingeAngleSensor(): Boolean = runCatching {
    packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
}.getOrDefault(false)

fun Context.isLargeScreenOrFoldableConfiguration(): Boolean {
    return resolveLargeScreenOrFoldableConfiguration(
        smallestScreenWidthDp = resources.configuration.smallestScreenWidthDp,
        hasHingeAngleSensor = hasFoldableHingeAngleSensor(),
    )
}


actual fun isLargeScreenOrFoldablePlatform(context: PlatformContext): Boolean =
    context.isLargeScreenOrFoldableConfiguration()
