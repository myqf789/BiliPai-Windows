package com.android.purebilibili.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalMediaQueryApi
import androidx.compose.ui.UiMediaScope
import androidx.compose.ui.mediaQuery
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.window.layout.WindowMetrics
import kotlin.math.min

fun resolveWindowWidthSizeClass(
    adaptiveSizeClass: androidx.window.core.layout.WindowSizeClass,
): WindowWidthSizeClass = when {
    adaptiveSizeClass.isWidthAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND
    ) -> WindowWidthSizeClass.ExtraLarge
    adaptiveSizeClass.isWidthAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND
    ) -> WindowWidthSizeClass.Large
    adaptiveSizeClass.isWidthAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND
    ) -> WindowWidthSizeClass.Expanded
    adaptiveSizeClass.isWidthAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
    ) -> WindowWidthSizeClass.Medium
    else -> WindowWidthSizeClass.Compact
}

fun resolveWindowHeightSizeClass(
    adaptiveSizeClass: androidx.window.core.layout.WindowSizeClass,
): WindowHeightSizeClass = when {
    adaptiveSizeClass.isHeightAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND
    ) -> WindowHeightSizeClass.Expanded
    adaptiveSizeClass.isHeightAtLeastBreakpoint(
        androidx.window.core.layout.WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND
    ) -> WindowHeightSizeClass.Medium
    else -> WindowHeightSizeClass.Compact
}

@OptIn(ExperimentalMediaQueryApi::class)
@Composable
fun rememberAppWindowAdaptiveInfo(
    windowSizeClass: WindowSizeClass,
    windowPosture: androidx.compose.material3.adaptive.Posture,
): AppWindowAdaptiveInfo {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val mediaPosture = mediaQuery { this.windowPosture }
    val foldingFeatureInfo = remember(windowPosture, mediaPosture) {
        windowPosture.toAppFoldingFeatureInfo(mediaPosture)
    }
    val activity = remember(context) { context.findHostActivity() }
    val displayRotation by produceState(
        initialValue = activity.resolveCurrentDisplayRotation(),
        key1 = activity,
    ) {
        val hostActivity = activity ?: return@produceState
        val displayManager = hostActivity.getSystemService(DisplayManager::class.java)
            ?: return@produceState
        fun refresh() {
            value = hostActivity.resolveCurrentDisplayRotation()
        }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                val activeDisplayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    hostActivity.display?.displayId
                } else {
                    @Suppress("DEPRECATION")
                    hostActivity.windowManager.defaultDisplay?.displayId
                }
                if (activeDisplayId == null || activeDisplayId == displayId) {
                    refresh()
                }
            }
        }
        refresh()
        displayManager.registerDisplayListener(listener, null)
        awaitDispose { displayManager.unregisterDisplayListener(listener) }
    }
    val displayContext = remember(
        activity,
        displayRotation,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        configuration.smallestScreenWidthDp,
        configuration.orientation,
        foldingFeatureInfo,
    ) {
        activity?.resolveAppDisplayContext(
            configuration = configuration,
            hasCurrentFoldingFeature = foldingFeatureInfo.posture != AppFoldPosture.None,
            foldPosture = foldingFeatureInfo.posture,
        ) ?: resolveAppDisplayContext(
            AppDisplayContextInput(
                currentWindowWidthDp = configuration.screenWidthDp,
                currentWindowHeightDp = configuration.screenHeightDp,
                smallestScreenWidthDp = configuration.smallestScreenWidthDp,
                configurationOrientation = configuration.orientation,
                hasCurrentFoldingFeature = foldingFeatureInfo.posture != AppFoldPosture.None,
                foldPosture = foldingFeatureInfo.posture,
            )
        )
    }
    val inputConnectionState by produceState(
        initialValue = context.hasPrecisePointer() to
            com.android.purebilibili.core.bridge.GamepadInputHooks.hasConnectedGamepad(context),
        key1 = context,
    ) {
        val inputManager = context.getSystemService(InputManager::class.java)
            ?: return@produceState
        fun refresh() {
            value = context.hasPrecisePointer() to
                com.android.purebilibili.core.bridge.GamepadInputHooks.hasConnectedGamepad(context)
        }
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refresh()

            override fun onInputDeviceRemoved(deviceId: Int) = refresh()

            override fun onInputDeviceChanged(deviceId: Int) = refresh()
        }
        inputManager.registerInputDeviceListener(listener, null)
        awaitDispose { inputManager.unregisterInputDeviceListener(listener) }
    }
    val (precisePointerConnected, gamepadConnected) = inputConnectionState
    val hardwareKeyboardConnected = configuration.keyboard != Configuration.KEYBOARD_NOKEYS
    val adaptiveInfo = remember(
        windowSizeClass,
        foldingFeatureInfo,
        displayContext,
        precisePointerConnected,
        hardwareKeyboardConnected,
        gamepadConnected,
    ) {
        AppWindowAdaptiveInfo(
            windowSizeClass = windowSizeClass,
            foldingFeature = foldingFeatureInfo,
            displayContext = displayContext,
            precisePointerConnected = precisePointerConnected,
            hardwareKeyboardConnected = hardwareKeyboardConnected,
            gamepadConnected = gamepadConnected,
        )
    }
    val strategySnapshot = remember(adaptiveInfo) {
        adaptiveInfo.toAdaptiveStrategySnapshot()
    }
    LaunchedEffect(strategySnapshot) {
        Logger.d("AppDisplayContext", formatAppAdaptiveStrategySnapshot(strategySnapshot))
    }
    return adaptiveInfo
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Suppress("DEPRECATION")
private fun Activity?.resolveCurrentDisplayRotation(): Int? {
    val host = this ?: return null
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) host.display?.rotation
        else host.windowManager.defaultDisplay?.rotation
    }.getOrNull()
}

@OptIn(ExperimentalMediaQueryApi::class)
private fun androidx.compose.material3.adaptive.Posture.toAppFoldingFeatureInfo(
    mediaPosture: UiMediaScope.WindowPosture,
): AppFoldingFeatureInfo {
    val hinges = hingeList.map { hinge ->
        AppHingeFeature(
            orientation = if (hinge.isVertical) {
                AppHingeOrientation.Vertical
            } else {
                AppHingeOrientation.Horizontal
            },
            bounds = IntRect(
                hinge.bounds.left.toInt(),
                hinge.bounds.top.toInt(),
                hinge.bounds.right.toInt(),
                hinge.bounds.bottom.toInt(),
            ),
            isSeparating = hinge.isSeparating,
            isOccluding = hinge.isOccluding,
            isFlat = hinge.isFlat,
        )
    }
    val halfOpenedHinges = hinges.filterNot { hinge -> hinge.isFlat }
    val queriedOrientation = when {
        mediaPosture.isTabletop -> AppHingeOrientation.Horizontal
        mediaPosture.folds.any { fold ->
            fold.state == UiMediaScope.FoldState.HalfOpened &&
                fold.orientation == UiMediaScope.FoldOrientation.Vertical
        } -> AppHingeOrientation.Vertical
        else -> AppHingeOrientation.None
    }
    // The two APIs collect window layout independently. Use the reported geometry while the
    // posture query is catching up, so a half-open window is never treated as fully unfolded.
    val postureHinge = halfOpenedHinges.firstOrNull { hinge -> hinge.orientation == queriedOrientation }
        ?: halfOpenedHinges.firstOrNull { hinge -> hinge.orientation == AppHingeOrientation.Horizontal }
        ?: halfOpenedHinges.firstOrNull()
    val primary = postureHinge ?: selectPrimaryHingeFeature(hinges)
        ?: return AppFoldingFeatureInfo()
    val posture = when (postureHinge?.orientation) {
        AppHingeOrientation.Horizontal -> AppFoldPosture.Tabletop
        AppHingeOrientation.Vertical -> AppFoldPosture.Book
        else -> AppFoldPosture.Flat
    }
    return AppFoldingFeatureInfo(
        posture = posture,
        hingeOrientation = primary.orientation,
        hingeBounds = primary.bounds,
        isSeparating = hinges.any { hinge -> hinge.isSeparating },
        isOccluding = hinges.any { hinge -> hinge.isOccluding },
        hinges = hinges,
    )
}

fun isPrecisePointerSource(sources: Int): Boolean {
    return (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
        (sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE ||
        (sources and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD ||
        (sources and InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS ||
        (sources and InputDevice.SOURCE_BLUETOOTH_STYLUS) == InputDevice.SOURCE_BLUETOOTH_STYLUS
}

private fun Context.hasPrecisePointer(): Boolean {
    val inputManager = getSystemService(InputManager::class.java) ?: return false
    return inputManager.inputDeviceIds.any { deviceId ->
        val device = inputManager.getInputDevice(deviceId) ?: return@any false
        val deviceEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || device.isEnabled
        deviceEnabled && isPrecisePointerSource(device.sources)
    }
}

/**
 * 📏 计算当前窗口尺寸类型
 */
@Composable
fun calculateWindowSizeClass(
    densityMultiplier: Float = 1f,
    metrics: WindowMetrics,
    maximumMetrics: WindowMetrics? = null,
    adaptiveWindowSizeClass: androidx.window.core.layout.WindowSizeClass,
): WindowSizeClass {
    val configuration = LocalConfiguration.current
    val widthDp = (configuration.screenWidthDp / densityMultiplier).dp
    val heightDp = (configuration.screenHeightDp / densityMultiplier).dp
    val currentDisplayMaximumMetrics = maximumMetrics ?: metrics
    val deviceWidthSizeClass = resolveStableDeviceWidthSizeClass(
        min(currentDisplayMaximumMetrics.widthDp, currentDisplayMaximumMetrics.heightDp).toInt()
    )
    
    val widthSizeClass = resolveWindowWidthSizeClass(adaptiveWindowSizeClass)
    val heightSizeClass = resolveWindowHeightSizeClass(adaptiveWindowSizeClass)
    
    return remember(widthDp, heightDp, widthSizeClass, heightSizeClass, deviceWidthSizeClass) {
        WindowSizeClass(
            widthSizeClass = widthSizeClass,
            heightSizeClass = heightSizeClass,
            widthDp = widthDp,
            heightDp = heightDp,
            deviceWidthSizeClass = deviceWidthSizeClass
        )
    }
}


