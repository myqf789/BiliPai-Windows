package com.android.purebilibili.feature.home

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.AppWindowSystemUiController
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.ui.setWindowStatusBarColor

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun SemanticsPropertyReceiver.setHomeTestTagsAsResourceId(enabled: Boolean) {
    testTagsAsResourceId = enabled
}

@Composable
internal actual fun rememberBenchmarkHomeNativePagerFlag(): Boolean? {
    if (!CoreFeatureRuntime.buildType.startsWith("benchmark")) return null
    val activity = LocalActivity.current
    return remember(activity) {
        activity?.intent?.takeIf { it.hasExtra("benchmark.homeNativePager") }
            ?.getBooleanExtra("benchmark.homeNativePager", false)
    }
}

@Composable
internal actual fun Modifier.homeReportFirstCardDrawn(
    onFirstCardDrawn: (() -> Unit)?,
): Modifier {
    val homeHostView = LocalView.current
    return remember(homeHostView, onFirstCardDrawn) {
        if (onFirstCardDrawn == null) {
            Modifier
        } else {
            var dispatched = false
            Modifier.drawWithContent {
                drawContent()
                if (!dispatched) {
                    dispatched = true
                    homeHostView.post { onFirstCardDrawn() }
                }
            }
        }
    }
}

@Composable
internal actual fun HomeHostEdgeToEdgeEffect() {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        AppWindowSystemUiController.ensureEdgeToEdge(window)
    }
}

@Composable
internal actual fun HomeHostSystemBarsEffect(
    context: PlatformContext,
    isTopLevelActive: Boolean,
    useDarkStatusBarIcons: Boolean,
    isLightBackground: Boolean,
) {
    val view = LocalView.current
    if (!view.isInEditMode && shouldApplyHomeSystemBars(isTopLevelActive)) {
        LaunchedEffect(view, isTopLevelActive, useDarkStatusBarIcons, isLightBackground) {
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            if (insetsController.isAppearanceLightStatusBars != useDarkStatusBarIcons) {
                insetsController.isAppearanceLightStatusBars = useDarkStatusBarIcons
            }
            if (insetsController.isAppearanceLightNavigationBars != isLightBackground) {
                insetsController.isAppearanceLightNavigationBars = isLightBackground
            }
            val systemBarsVisible = ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.systemBars()) ?: true
            if (!systemBarsVisible) return@LaunchedEffect
            if (insetsController.systemBarsBehavior != WindowInsetsControllerCompat.BEHAVIOR_DEFAULT) {
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            }
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            setWindowStatusBarColor(window, android.graphics.Color.TRANSPARENT)
            setWindowNavigationBarColor(window, android.graphics.Color.TRANSPARENT)
        }
    }
}
