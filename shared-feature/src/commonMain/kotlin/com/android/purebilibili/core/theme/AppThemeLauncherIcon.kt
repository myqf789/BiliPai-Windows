package com.android.purebilibili.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.bridge.AppThemeLauncherHooks
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.resolveBiliPaiThemeIconIndex


val LocalAppThemeIconPaletteIndex = staticCompositionLocalOf {
    com.android.purebilibili.core.store.DEFAULT_BILIPAI_THEME_ICON_INDEX
}

val LocalAppThemeIconPrimary = staticCompositionLocalOf { Color.Unspecified }

/** 独立图标配色与应用主色在此合流，预览与桌面始终使用同一个匹配索引。 */
@Composable
fun rememberAppThemeIconPaletteIndex(primary: Color): Int {
    val context = LocalPlatformContext.current.appScopeContext()
    val customFlow = remember(context) {
        com.android.purebilibili.core.store.getBiliPaiIconColorSettings(context)
    }
    val colors by customFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { com.android.purebilibili.core.store.getBiliPaiIconColorSettingsSync(context) },
    )
    return resolveBiliPaiThemeIconIndex(colors.foreground ?: primary.toArgb(), colors.background)
}

/** 仅应用主窗口调用，使用最终色板端点；取色预览和主题动画帧不写桌面状态。 */
@Composable
fun SyncAppThemeLauncherIcon(paletteIndex: Int) {
    val context = LocalPlatformContext.current.appScopeContext()
    val iconFlow = remember(context) { SettingsManager.getAppIcon(context) }
    val icon by iconFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.getAppIconSync(context) },
    )
    val splashFlow = remember(context) { SettingsManager.getSplashIconAnimationEnabled(context) }
    val splashVisible by splashFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.isSplashIconAnimationEnabledSync(context) },
    )
    LaunchedEffect(context, paletteIndex, icon, splashVisible) {
        AppThemeLauncherHooks.onSyncThemeIcon(context, paletteIndex)
    }
}
