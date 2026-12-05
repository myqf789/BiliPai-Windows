package com.android.purebilibili.feature.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.getWindowNavigationBarColor
import com.android.purebilibili.core.ui.performance.applyPreferredDisplayMode
import com.android.purebilibili.core.ui.performance.displayModePreferenceLabel
import com.android.purebilibili.core.ui.performance.supportedAppDisplayModes
import com.android.purebilibili.core.ui.setWindowNavigationBarColor

@Composable
internal actual fun ConfigureAppearanceSystemBars() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val originalNavBarColor = window?.let(::getWindowNavigationBarColor)
            ?: AndroidColor.TRANSPARENT
        if (window != null) {
            setWindowNavigationBarColor(window, AndroidColor.TRANSPARENT)
        }
        onDispose {
            if (window != null) {
                setWindowNavigationBarColor(window, originalNavBarColor)
            }
        }
    }
}

@Composable
internal actual fun rememberPlatformSupportedDisplayModes(): List<PlatformDisplayModeOption> {
    val activity = LocalContext.current as? Activity
    return remember(activity) {
        activity?.supportedAppDisplayModes().orEmpty().map { mode ->
            PlatformDisplayModeOption(
                modeId = mode.modeId,
                label = displayModePreferenceLabel(mode),
            )
        }
    }
}

internal actual fun applyPlatformPreferredDisplayMode(
    context: PlatformContext,
    modeId: Int,
) {
    (context as? Activity)?.applyPreferredDisplayMode(modeId)
}

internal actual fun restartPlatformApp(context: PlatformContext) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    (context as? Activity)?.finishAffinity()
    context.startActivity(launchIntent)
}
