package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.BottomBarSearchAutoExpandMode
import com.android.purebilibili.core.store.BottomBarSearchLayoutMode
import com.android.purebilibili.core.store.DEFAULT_APP_ICON_KEY
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.LiquidGlassMode
import com.android.purebilibili.core.store.LiquidGlassStyle
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_TRANSITION_CUSTOM_DEFAULT_MILLIS
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionSpeed
import com.android.purebilibili.core.util.CacheUtils
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec

enum class SettingsDiagnosticsLoadState {
    NOT_LOADED,
    LOADING,
    LOADED,
}

internal fun shouldStartSettingsDiagnostics(
    loadState: SettingsDiagnosticsLoadState,
    jobActive: Boolean,
): Boolean = loadState != SettingsDiagnosticsLoadState.LOADED && !jobActive

data class SettingsUiState(
    val themeSelection: AppUiStyle = AppUiStyle.MATERIAL3,
    val hwDecode: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val darkThemeSchedule: DarkThemeSchedule = DarkThemeSchedule(),
    val darkThemeStyle: DarkThemeStyle = DarkThemeStyle.DEFAULT,
    val appLanguage: AppLanguage = AppLanguage.FOLLOW_SYSTEM,
    val dynamicColor: Boolean = true,
    val md3ColorSource: Md3ColorSource = Md3ColorSource.FOLLOW_WALLPAPER,
    val md3CustomColorHex: String = "#007AFF",
    val seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
    val colorStyle: PaletteStyle = PaletteStyle.TonalSpot,
    val colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    val colorContrast: Contrast = Contrast.Default,
    val appFontSizePreset: AppFontSizePreset = AppFontSizePreset.DEFAULT,
    val appFontWeightPreset: AppFontWeightPreset = AppFontWeightPreset.FOLLOW_THEME,
    val appFontFileName: String = "",
    val appFontDisplayName: String = "",
    val appUiScalePreset: AppUiScalePreset = AppUiScalePreset.STANDARD,
    val appDpiOverridePercent: Int = 0,
    val bgPlay: Boolean = false,
    val gestureSensitivity: Float = 1.0f,
    val themeColorIndex: Int = 0,
    val appIcon: String = DEFAULT_APP_ICON_KEY,
    val appIconStyle: AppIconStyle = AppIconStyle.AUTO,
    val appListItemStyle: AppListItemStyle = AppListItemStyle.AUTO,
    val isBottomBarFloating: Boolean = true,
    val bottomBarLabelMode: Int = 1,
    val headerBlurEnabled: Boolean = true,
    val progressiveTopBlurEnabled: Boolean = true,
    val progressiveTopFadeEnabled: Boolean = true,
    val bottomBarBlurEnabled: Boolean = true,
    val blurIntensity: BlurIntensity = BlurIntensity.THIN,
    val displayMode: Int = 0,
    val cardAnimationEnabled: Boolean = false,
    val cardTransitionEnabled: Boolean = false,
    val videoSharedTransitionSpeed: VideoSharedTransitionSpeed = VideoSharedTransitionSpeed.STANDARD,
    val videoSharedTransitionCustomDurationMillis: Int =
        VIDEO_SHARED_TRANSITION_CUSTOM_DEFAULT_MILLIS,
    val smartVisualGuardEnabled: Boolean = false,
    val cacheSize: String = "计算中…",
    val cacheBreakdown: CacheUtils.CacheBreakdown? = null,
    val installedApkSha256: String? = null,
    val currentReleaseEvidence: AppUpdateCheckResult? = null,
    val diagnosticsLoadState: SettingsDiagnosticsLoadState =
        SettingsDiagnosticsLoadState.NOT_LOADED,
    val auto1080p: Boolean = true,
    val autoSkipOpEd: Boolean = false,
    val prefetchVideo: Boolean = false,
    val doubleTapLike: Boolean = true,
    val sponsorBlockEnabled: Boolean = false,
    val sponsorBlockAutoSkip: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val topBarLiquidGlassEnabled: Boolean = false,
    val homeSearchLiquidGlassEnabled: Boolean = false,
    val bottomBarLiquidGlassEnabled: Boolean = true,
    val bottomBarSearchEnabled: Boolean = false,
    val bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    val bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    val androidNativeLiquidGlassEnabled: Boolean = true,
    val liquidGlassStyle: LiquidGlassStyle = LiquidGlassStyle.CLASSIC,
    val liquidGlassMode: LiquidGlassMode = LiquidGlassMode.BALANCED,
    val liquidGlassStrength: Float = 0.52f,
    val liquidGlassProgress: Float = 0.5f,
    val tabletUseSidebar: Boolean = false,
    val isHeaderCollapseEnabled: Boolean = true,
    val gridColumnCount: Int = 0,
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset = HomeFeedCardWidthPreset.AUTO,
) {
    val isLiquidGlassEnabled: Boolean
        get() = androidNativeLiquidGlassEnabled
}
