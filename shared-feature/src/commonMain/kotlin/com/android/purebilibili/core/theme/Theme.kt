// 文件路径: core/theme/Theme.kt
package com.android.purebilibili.core.theme

import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.platformDynamicDarkColorScheme
import com.android.purebilibili.core.platform.platformDynamicLightColorScheme
import com.android.purebilibili.core.platform.platformSdkInt

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.LocalAppIconStyle
import com.android.purebilibili.core.ui.LocalAppListItemStyle
import com.android.purebilibili.core.ui.resolveAppIconStyle
import com.android.purebilibili.core.ui.resolveAppListItemStyle
import com.android.purebilibili.core.store.ThemeRoleOverrides
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.android.purebilibili.feature.settings.normalizeMd3CustomColorHex
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

// --- 扩展颜色定义 ---
private val LightSurfaceVariant = Color(0xFFF1F2F3)

//  [优化] 根据主题色索引生成配色方案
private fun createDarkColorScheme(primaryColor: Color) = darkColorScheme(
    primary = primaryColor,
    onPrimary = White,
    primaryContainer = primaryColor.copy(alpha = 0.3f), //  Container derived from primary
    onPrimaryContainer = primaryColor.copy(alpha = 1f), // Stronger primary for content
    secondary = primaryColor.copy(alpha = 0.85f),
    secondaryContainer = primaryColor.copy(alpha = 0.2f), //  Container derived from primary
    onSecondaryContainer = primaryColor.copy(alpha = 0.9f),
    background = DarkBackground, // iOS User Interface Black
    surface = DarkSurface, // iOS System Gray 6 (Dark)
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = DarkSurfaceElevated, // iOS System Gray 5 (Dark)
    outline = iOSSystemGray3Dark,
    outlineVariant = iOSSystemGray4Dark,
    surfaceTint = Color.Transparent
)

private fun createAmoledDarkColorScheme(primaryColor: Color) = darkColorScheme(
    primary = primaryColor,
    onPrimary = White,
    primaryContainer = primaryColor.copy(alpha = 0.32f),
    onPrimaryContainer = primaryColor,
    secondary = primaryColor.copy(alpha = 0.9f),
    secondaryContainer = primaryColor.copy(alpha = 0.22f),
    onSecondaryContainer = primaryColor,
    background = Black,
    surface = Black,
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFF050505),
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = Color(0xFF090909),
    outline = Color(0xFF262626),
    outlineVariant = Color(0xFF1A1A1A),
    surfaceTint = Color.Transparent
)

fun resolveEffectiveDynamicColorEnabled(
    dynamicColorEnabled: Boolean,
    amoledDarkTheme: Boolean,
    uiStyle: AppUiStyle
): Boolean = dynamicColorEnabled

fun createIosColorScheme(
    primaryColor: Color,
    darkTheme: Boolean,
    amoledDarkTheme: Boolean
): ColorScheme = when {
    darkTheme && amoledDarkTheme -> createAmoledDarkColorScheme(primaryColor)
    darkTheme -> createDarkColorScheme(primaryColor)
    else -> createLightColorScheme(primaryColor)
}

fun alignIosColorSchemeWithDynamicAccent(
    baseScheme: ColorScheme,
    dynamicAccentScheme: ColorScheme
): ColorScheme = baseScheme.copy(
    primary = dynamicAccentScheme.primary,
    onPrimary = dynamicAccentScheme.onPrimary,
    primaryContainer = dynamicAccentScheme.primaryContainer,
    onPrimaryContainer = dynamicAccentScheme.onPrimaryContainer,
    secondary = dynamicAccentScheme.secondary,
    onSecondary = dynamicAccentScheme.onSecondary,
    secondaryContainer = dynamicAccentScheme.secondaryContainer,
    onSecondaryContainer = dynamicAccentScheme.onSecondaryContainer,
    tertiary = dynamicAccentScheme.tertiary,
    onTertiary = dynamicAccentScheme.onTertiary,
    tertiaryContainer = dynamicAccentScheme.tertiaryContainer,
    onTertiaryContainer = dynamicAccentScheme.onTertiaryContainer
)

fun shouldObserveSystemWallpaperForDynamicColor(
    dynamicColorActive: Boolean,
    sdkInt: Int
): Boolean {
    return dynamicColorActive && sdkInt >= 31
}

fun resolveMd3DynamicColorEnabled(
    source: Md3ColorSource,
    sdkInt: Int
): Boolean {
    return source != Md3ColorSource.CUSTOM && sdkInt >= 31
}

fun resolveMd3ThemeSeedColor(
    source: Md3ColorSource,
    customColorHex: String,
    themeColorIndex: Int,
    wallpaperSeed: Color? = null,
): Color {
    return when (source) {
        Md3ColorSource.FOLLOW_WALLPAPER -> ThemeColors.getOrElse(
            normalizeThemeColorIndex(themeColorIndex)
        ) { iOSSystemBlue }
        Md3ColorSource.CUSTOM -> parseMd3CustomColorHex(customColorHex)
        Md3ColorSource.WALLPAPER_RETONED -> wallpaperSeed ?: ThemeColors.getOrElse(
            normalizeThemeColorIndex(themeColorIndex)
        ) { iOSSystemBlue }
    }
}

fun parseMd3CustomColorHex(
    rawValue: String
): Color {
    val normalized = normalizeMd3CustomColorHex(rawValue)
    val rgb = normalized.removePrefix("#").toLong(radix = 16)
    return Color(0xFF000000 or rgb)
}

fun formatMd3CustomColorHex(color: Color): String {
    val rgb = color.toArgb() and 0x00FFFFFF
    return "#${rgb.toString(16).uppercase().padStart(6, '0')}"
}

fun resolveMiuixColorSchemeMode(
    themeMode: AppThemeMode,
    dynamicColorEnabled: Boolean
): ColorSchemeMode {
    // AndroidX resolves wallpaper palettes and MaterialKolor resolves custom seed
    // palettes before the Miuix bridge, so keep Miuix on the explicit bridged colors.
    return when (themeMode) {
        AppThemeMode.FOLLOW_SYSTEM -> ColorSchemeMode.System
        AppThemeMode.LIGHT -> ColorSchemeMode.Light
        AppThemeMode.DARK -> ColorSchemeMode.Dark
    }
}

fun shouldUseNativeMiuixPalette(uiStyle: AppUiStyle): Boolean =
    uiStyle == AppUiStyle.MIUIX

fun resolvePaletteStylePreference(rawValue: String?): PaletteStyle {
    return runCatching {
        rawValue?.let(PaletteStyle::parse)
    }.getOrNull() ?: PaletteStyle.TonalSpot
}

fun resolveColorSpecPreference(rawValue: String?): ColorSpec.SpecVersion {
    return runCatching {
        rawValue?.let(ColorSpec.SpecVersion::valueOf)
    }.getOrNull() ?: ColorSpec.SpecVersion.SPEC_2025
}

/**
 * 对比度档。PiliPlus 用 flex_seed_scheme 的 FlexTones 变体覆盖高对比需求
 * （highContrast / ultraContrast），MaterialKolor 这边用原生的 Contrast 表达同一意图。
 */
fun resolveColorContrastPreference(rawValue: String?): Contrast {
    return runCatching {
        rawValue?.let(Contrast::valueOf)
    }.getOrNull() ?: Contrast.Default
}

data class MiuixMaterialBridge(
    val primary: Color,
    val onPrimary: Color,
    val primaryFixed: Color,
    val onPrimaryFixed: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color
)

fun createMiuixMaterialBridge(colorScheme: ColorScheme): MiuixMaterialBridge {
    return MiuixMaterialBridge(
        primary = colorScheme.primary,
        onPrimary = colorScheme.onPrimary,
        primaryFixed = colorScheme.primaryFixed,
        onPrimaryFixed = colorScheme.onPrimaryFixed,
        primaryContainer = colorScheme.primaryContainer,
        onPrimaryContainer = colorScheme.onPrimaryContainer,
        secondary = colorScheme.secondary,
        onSecondary = colorScheme.onSecondary,
        secondaryContainer = colorScheme.secondaryContainer,
        onSecondaryContainer = colorScheme.onSecondaryContainer,
        tertiary = colorScheme.tertiary,
        onTertiary = colorScheme.onTertiary,
        tertiaryContainer = colorScheme.tertiaryContainer,
        onTertiaryContainer = colorScheme.onTertiaryContainer,
        error = colorScheme.error,
        onError = colorScheme.onError,
        errorContainer = colorScheme.errorContainer,
        onErrorContainer = colorScheme.onErrorContainer,
        background = colorScheme.background,
        onBackground = colorScheme.onBackground,
        surface = colorScheme.surface,
        onSurface = colorScheme.onSurface,
        surfaceVariant = colorScheme.surfaceVariant,
        onSurfaceVariant = colorScheme.onSurfaceVariant,
        surfaceContainer = colorScheme.surfaceContainer,
        surfaceContainerHigh = colorScheme.surfaceContainerHigh,
        surfaceContainerHighest = colorScheme.surfaceContainerHighest,
        outline = colorScheme.outline,
        outlineVariant = colorScheme.outlineVariant
    )
}

fun resolveMaterialColorSchemeFromMiuixBridge(
    bridge: MiuixMaterialBridge,
    amoledDarkTheme: Boolean
): ColorScheme {
    val baseScheme = if (bridge.background.luminance() < 0.5f) {
        darkColorScheme(
            primary = bridge.primary,
            onPrimary = bridge.onPrimary,
            primaryContainer = bridge.primaryContainer,
            onPrimaryContainer = bridge.onPrimaryContainer,
            secondary = bridge.secondary,
            onSecondary = bridge.onSecondary,
            secondaryContainer = bridge.secondaryContainer,
            onSecondaryContainer = bridge.onSecondaryContainer,
            tertiary = bridge.tertiary,
            onTertiary = bridge.onTertiary,
            tertiaryContainer = bridge.tertiaryContainer,
            onTertiaryContainer = bridge.onTertiaryContainer,
            error = bridge.error,
            onError = bridge.onError,
            background = bridge.background,
            onBackground = bridge.onBackground,
            surface = bridge.surface,
            onSurface = bridge.onSurface,
            surfaceVariant = bridge.surfaceVariant,
            onSurfaceVariant = bridge.onSurfaceVariant,
            surfaceContainer = bridge.surfaceContainer,
            surfaceContainerHigh = bridge.surfaceContainerHigh,
            outline = bridge.outline,
            outlineVariant = bridge.outlineVariant
        )
    } else {
        lightColorScheme(
            primary = bridge.primary,
            onPrimary = bridge.onPrimary,
            primaryContainer = bridge.primaryContainer,
            onPrimaryContainer = bridge.onPrimaryContainer,
            secondary = bridge.secondary,
            onSecondary = bridge.onSecondary,
            secondaryContainer = bridge.secondaryContainer,
            onSecondaryContainer = bridge.onSecondaryContainer,
            tertiary = bridge.tertiary,
            onTertiary = bridge.onTertiary,
            tertiaryContainer = bridge.tertiaryContainer,
            onTertiaryContainer = bridge.onTertiaryContainer,
            error = bridge.error,
            onError = bridge.onError,
            background = bridge.background,
            onBackground = bridge.onBackground,
            surface = bridge.surface,
            onSurface = bridge.onSurface,
            surfaceVariant = bridge.surfaceVariant,
            onSurfaceVariant = bridge.onSurfaceVariant,
            surfaceContainer = bridge.surfaceContainer,
            surfaceContainerHigh = bridge.surfaceContainerHigh,
            outline = bridge.outline,
            outlineVariant = bridge.outlineVariant
        )
    }
    return if (amoledDarkTheme) {
        applyAmoledSurfaceOverrides(baseScheme)
    } else {
        baseScheme
    }
}

/**
 * Keep upstream neutral/control roles; only the user's accent is adapted from Material.
 * Dark canvas roles honor the ordinary/AMOLED preference; light colors and native
 * control roles retain Miuix defaults unless advanced custom roles are explicitly enabled.
 * Both theme APIs consume this resolved palette.
 */
fun resolveNativeMiuixColors(
    scheme: ColorScheme,
    darkTheme: Boolean,
    amoledDarkTheme: Boolean = false,
    customRolesEnabled: Boolean = false,
): top.yukonga.miuix.kmp.theme.Colors {
    // 仅显式开启高级自定义时映射背景、卡片、文字与控件；玻璃开关共用此色板。
    // 手动背景优先于 AMOLED 预设，关闭自定义后恢复下面的原生角色。
    if (customRolesEnabled) {
        return resolveMiuixColorsFromMaterialBridge(createMiuixMaterialBridge(scheme), darkTheme)
    }
    val upstream = if (darkTheme) miuixDarkColorScheme() else miuixLightColorScheme()
    // Upstream's dark surface is already pure black. Give ordinary dark mode a
    // charcoal canvas, and apply AMOLED roles before bridging both theme APIs.
    val base = when {
        !darkTheme -> upstream
        amoledDarkTheme -> {
            val amoled = applyAmoledSurfaceOverrides(scheme)
            upstream.copy(
                background = amoled.background,
                surface = amoled.surface,
                surfaceVariant = amoled.surfaceVariant,
                surfaceContainer = amoled.surfaceContainer,
                surfaceContainerHigh = amoled.surfaceContainerHigh,
                surfaceContainerHighest = amoled.surfaceContainerHighest,
                outline = amoled.outline,
                dividerLine = amoled.outlineVariant,
            )
        }
        else -> upstream.copy(background = Color(0xFF121212), surface = Color(0xFF121212))
    }
    val accentScheme = scheme.copy(
        surface = base.surface,
        primaryFixed = scheme.primaryFixed,
        onPrimaryFixed = scheme.onPrimaryFixed,
        primaryContainer = scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
    )
    val accent = resolveMiuixColorsFromMaterialBridge(createMiuixMaterialBridge(accentScheme), darkTheme)
    return base.copy(
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primaryVariant = accent.primaryVariant,
        onPrimaryVariant = accent.onPrimaryVariant,
        primaryContainer = accent.primaryContainer,
        onPrimaryContainer = accent.onPrimaryContainer,
        tertiaryContainer = scheme.tertiaryContainer,
        onTertiaryContainer = scheme.onTertiaryContainer,
        sliderKeyPoint = scheme.primary.copy(alpha = base.sliderKeyPoint.alpha),
        sliderKeyPointForeground = scheme.primary,
        error = scheme.error,
        onError = scheme.onError,
        errorContainer = scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        // Search and quality rows need readable container text. Keep onSecondary
        // at its native value: Miuix uses it for the unchecked switch thumb.
        // Glass controls use their separate renderer; do not compensate here.
        onSecondaryContainer = base.onSurface,
        onSecondaryContainerVariant = base.onSurface,
        onSurfaceContainerHigh = base.onSurface,
        onSurfaceContainerVariant = base.onSurface,
    )
}

/** Material-backed content consumes the same semantic palette as native Miuix components.
 *  The Material canvas maps to the upstream `surface` role so chrome, lists, and the top
 *  bar share one tone while cards stay on `surfaceContainer`. */
fun alignMaterialSurfacesWithMiuix(
    scheme: ColorScheme,
    colors: top.yukonga.miuix.kmp.theme.Colors,
    preserveMaterialAccentRoles: Boolean = false,
): ColorScheme {
    val isDark = colors.background.luminance() < 0.5f
    return scheme.copy(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryFixed = colors.primaryVariant,
        onPrimaryFixed = colors.onPrimaryVariant,
        primaryContainer = colors.primaryContainer,
        onPrimaryContainer = colors.onPrimaryContainer,
        secondary = if (preserveMaterialAccentRoles) scheme.secondary else colors.secondary,
        onSecondary = if (preserveMaterialAccentRoles) scheme.onSecondary else colors.onSecondary,
        secondaryContainer = colors.secondaryContainer,
        onSecondaryContainer = colors.onSecondaryContainer,
        tertiary = if (preserveMaterialAccentRoles) scheme.tertiary else colors.primary,
        onTertiary = if (preserveMaterialAccentRoles) scheme.onTertiary else colors.onPrimary,
        tertiaryContainer = colors.tertiaryContainer,
        onTertiaryContainer = colors.onTertiaryContainer,
        error = colors.error,
        onError = colors.onError,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.onErrorContainer,
        background = colors.surface,
        onBackground = colors.onSurface,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.surfaceVariant,
        onSurfaceVariant = colors.onSurfaceVariantSummary,
        surfaceTint = Color.Transparent,
        inversePrimary = colors.primaryVariant,
        inverseSurface = colors.onSurface,
        inverseOnSurface = colors.surface,
        outline = colors.outline,
        outlineVariant = colors.dividerLine,
        scrim = colors.windowDimming,
        surfaceBright = if (isDark) colors.surfaceContainerHighest else colors.surface,
        surfaceDim = if (isDark) colors.surface else colors.surfaceContainerHighest,
        surfaceContainerLowest = if (isDark) colors.surface else colors.surfaceContainer,
        surfaceContainerLow = colors.surfaceContainer,
        surfaceContainer = colors.surfaceContainer,
        surfaceContainerHigh = colors.surfaceContainerHigh,
        surfaceContainerHighest = colors.surfaceContainerHighest,
    )
}

fun resolveMiuixColorsFromMaterialBridge(
    bridge: MiuixMaterialBridge,
    darkTheme: Boolean,
    useMonetMapping: Boolean = false,
): top.yukonga.miuix.kmp.theme.Colors {
    val base = if (darkTheme) miuixDarkColorScheme() else miuixLightColorScheme()
    val disabledPrimary = opaqueCompositeOver(bridge.primary.copy(alpha = 0.38f), bridge.surface)
    val disabledOnPrimary = opaqueCompositeOver(bridge.onPrimary.copy(alpha = 0.38f), disabledPrimary)
    val disabledPrimaryButton = opaqueCompositeOver(bridge.primary.copy(alpha = 0.38f), bridge.surface)
    val disabledOnPrimaryButton = opaqueCompositeOver(
        bridge.onPrimary.copy(alpha = 0.6f),
        disabledPrimaryButton,
    )
    val disabledSecondary = opaqueCompositeOver(bridge.outlineVariant.copy(alpha = 0.5f), bridge.surface)
    val disabledOnSecondary = opaqueCompositeOver(bridge.onSurface.copy(alpha = 0.38f), disabledSecondary)
    val disabledSecondaryVariant = opaqueCompositeOver(
        bridge.surfaceContainerHigh.copy(alpha = 0.6f),
        bridge.surface,
    )
    val disabledOnSecondaryVariant = opaqueCompositeOver(
        bridge.onSurface.copy(alpha = 0.38f),
        disabledSecondaryVariant,
    )
    return base.copy(
        primary = bridge.primary,
        onPrimary = bridge.onPrimary,
        primaryVariant = bridge.primaryFixed,
        onPrimaryVariant = bridge.onPrimaryFixed,
        errorContainer = bridge.errorContainer,
        onErrorContainer = bridge.onErrorContainer,
        disabledPrimary = disabledPrimary,
        disabledOnPrimary = disabledOnPrimary,
        disabledPrimaryButton = disabledPrimaryButton,
        disabledOnPrimaryButton = disabledOnPrimaryButton,
        disabledPrimarySlider = disabledPrimary,
        primaryContainer = bridge.primaryContainer,
        onPrimaryContainer = bridge.onPrimaryContainer,
        secondary = bridge.outlineVariant,
        onSecondary = if (useMonetMapping) bridge.outline else resolveReadableTextColor(
            candidate = bridge.outline,
            background = bridge.outlineVariant,
            fallback = bridge.onSurface,
            minimumContrast = ACCESSIBLE_TEXT_MIN_CONTRAST,
        ),
        secondaryVariant = bridge.surfaceContainerHigh,
        onSecondaryVariant = bridge.onSurface,
        disabledSecondary = disabledSecondary,
        disabledOnSecondary = disabledOnSecondary,
        disabledSecondaryVariant = disabledSecondaryVariant,
        disabledOnSecondaryVariant = disabledOnSecondaryVariant,
        secondaryContainer = bridge.secondaryContainer,
        onSecondaryContainer = bridge.onSecondaryContainer,
        secondaryContainerVariant = bridge.surfaceContainerHighest,
        onSecondaryContainerVariant = bridge.onSurfaceVariant,
        tertiaryContainer = bridge.tertiaryContainer,
        onTertiaryContainer = bridge.onTertiaryContainer,
        tertiaryContainerVariant = bridge.onTertiaryContainer,
        error = bridge.error,
        onError = bridge.onError,
        background = bridge.background,
        onBackground = bridge.onBackground,
        onBackgroundVariant = if (useMonetMapping) bridge.primary else bridge.onSurfaceVariant,
        surface = bridge.surface,
        onSurface = bridge.onSurface,
        surfaceVariant = bridge.surfaceVariant,
        onSurfaceSecondary = opaqueCompositeOver(bridge.onSurface.copy(alpha = 0.8f), bridge.surface),
        onSurfaceVariantSummary = bridge.onSurfaceVariant,
        onSurfaceVariantActions = bridge.onSurfaceVariant,
        disabledOnSurface = opaqueCompositeOver(bridge.onSurface.copy(alpha = 0.38f), bridge.surface),
        surfaceContainer = bridge.surfaceContainer,
        onSurfaceContainer = bridge.onSurface,
        onSurfaceContainerVariant = bridge.onSurfaceVariant,
        surfaceContainerHigh = bridge.surfaceContainerHigh,
        onSurfaceContainerHigh = opaqueCompositeOver(
            bridge.onSurface.copy(alpha = 0.8f),
            bridge.surfaceContainerHigh,
        ),
        surfaceContainerHighest = bridge.surfaceContainerHighest,
        onSurfaceContainerHighest = bridge.onSurface,
        outline = bridge.outline,
        dividerLine = bridge.outlineVariant,
        windowDimming = Color.Black.copy(alpha = if (darkTheme) 0.6f else 0.3f),
        sliderKeyPoint = bridge.primary,
        sliderKeyPointForeground = bridge.surfaceContainerHigh,
        sliderBackground = opaqueCompositeOver(bridge.primary.copy(alpha = 0.2f), bridge.surface),
    )
}

fun applyAmoledSurfaceOverrides(
    baseScheme: ColorScheme
): ColorScheme = baseScheme.copy(
    background = Black,
    surface = Black,
    surfaceVariant = Color(0xFF050505),
    surfaceContainerLowest = Black,
    surfaceContainerLow = Color(0xFF050505),
    surfaceContainer = Color(0xFF090909),
    surfaceContainerHigh = Color(0xFF121212),
    surfaceContainerHighest = Color(0xFF1A1A1A),
    surfaceBright = Color(0xFF0D0D0D),
    surfaceDim = Black,
    outline = Color(0xFF262626),
    outlineVariant = Color(0xFF1A1A1A)
)

private fun createLightColorScheme(primaryColor: Color) = lightColorScheme(
    primary = primaryColor,
    onPrimary = White,
    primaryContainer = primaryColor.copy(alpha = 0.15f), //  Container derived from primary (ligther for light mode)
    onPrimaryContainer = primaryColor,
    secondary = primaryColor.copy(alpha = 0.8f),
    secondaryContainer = primaryColor.copy(alpha = 0.1f), //  Container derived from primary
    onSecondaryContainer = primaryColor,
    background = iOSSystemGray6, // Use iOS System Gray 6 for main background (grouped table view style)
    surface = White, // iOS cards are usually white
    onSurface = TextPrimary,
    surfaceVariant = iOSSystemGray5, // Separators / Higher groupings
    onSurfaceVariant = TextSecondary,
    surfaceContainer = iOSSystemGray5, // iOS System Gray 5 (Light)
    outline = iOSSystemGray3,
    outlineVariant = iOSSystemGray4,
    surfaceTint = Color.Transparent
)

// 保留默认配色作为后备 (使用 iOS 系统蓝)
private val DarkColorScheme = createDarkColorScheme(iOSSystemBlue)
private val LightColorScheme = createLightColorScheme(iOSSystemBlue)

/**
 * ON_RESUME 兜底重读系统壁纸配色的最小间隔。
 *
 * 重读会重算 dynamic color scheme 并让整棵树重新取色，成本不低。短时间内的多次前后台切换
 * （看通知、切一下别的应用再回来）不该每次都付这笔钱，因此加一个节流窗口。
 */
const val SYSTEM_WALLPAPER_PALETTE_RESUME_MIN_INTERVAL_MS = 10_000L

fun shouldRefreshSystemWallpaperPaletteOnResume(
    lastRefreshAtMs: Long?,
    nowMs: Long,
    minIntervalMs: Long = SYSTEM_WALLPAPER_PALETTE_RESUME_MIN_INTERVAL_MS,
): Boolean {
    val last = lastRefreshAtMs ?: return true
    return nowMs - last >= minIntervalMs
}

fun createMiuixAlignedColorScheme(
    primaryColor: Color,
    darkTheme: Boolean,
    amoledDarkTheme: Boolean
): ColorScheme {
    return if (darkTheme) {
        if (amoledDarkTheme) {
            darkColorScheme(
                primary = primaryColor,
                onPrimary = White,
                primaryContainer = primaryColor.copy(alpha = 0.32f),
                onPrimaryContainer = primaryColor,
                secondary = primaryColor.copy(alpha = 0.9f),
                secondaryContainer = primaryColor.copy(alpha = 0.22f),
                onSecondaryContainer = primaryColor,
                background = Black,
                surface = Black,
                onSurface = Color(0xFFF2F2F2),
                surfaceVariant = Color(0xFF121212),
                onSurfaceVariant = Color(0xFF98989D),
                surfaceContainer = Color(0xFF0D0D0D),
                surfaceContainerHigh = Color(0xFF1A1A1A),
                surfaceContainerHighest = Color(0xFF242424),
                outline = Color(0xFF48484A),
                outlineVariant = Color(0xFF262626),
                // 显式透明：tonal elevation 表面不得被未调和的种子 primary 染色
                surfaceTint = Color.Transparent
            )
        } else {
            darkColorScheme(
                primary = primaryColor,
                onPrimary = White,
                primaryContainer = primaryColor.copy(alpha = 0.3f),
                onPrimaryContainer = primaryColor,
                secondary = primaryColor.copy(alpha = 0.85f),
                secondaryContainer = primaryColor.copy(alpha = 0.2f),
                onSecondaryContainer = primaryColor,
                background = Color(0xFF0D0D0D),
                surface = Color(0xFF121212),
                onSurface = Color(0xFFF2F2F2),
                surfaceVariant = Color(0xFF242424),
                onSurfaceVariant = Color(0xFF98989D),
                surfaceContainer = Color(0xFF242424),
                surfaceContainerHigh = Color(0xFF2C2C2E),
                surfaceContainerHighest = Color(0xFF383838),
                outline = Color(0xFF48484A),
                outlineVariant = Color(0xFF3A3A3C),
                surfaceTint = Color.Transparent
            )
        }
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = White,
            primaryContainer = primaryColor.copy(alpha = 0.15f),
            onPrimaryContainer = primaryColor,
            secondary = primaryColor.copy(alpha = 0.8f),
            secondaryContainer = primaryColor.copy(alpha = 0.1f),
            onSecondaryContainer = primaryColor,
            background = Color(0xFFF7F7F7),
            surface = White,
            onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFF0F0F0),
            onSurfaceVariant = Color(0xFF6C6C70),
            surfaceContainer = Color(0xFFF2F2F7),
            surfaceContainerHigh = Color(0xFFE8E8E8),
            surfaceContainerHighest = Color(0xFFE5E5EA),
            outline = Color(0xFFD1D1D6),
            outlineVariant = Color(0xFFE5E5EA),
            surfaceTint = Color.Transparent
        )
    }
}

@Composable
private fun rememberBiliPaiStyleColorScheme(
    seedColor: Color,
    darkTheme: Boolean,
    amoledDarkTheme: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpec.SpecVersion,
    uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    dynamicBaseScheme: ColorScheme? = null,
    colorContrast: Contrast = Contrast.Default,
    seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
): ColorScheme = remember(
    seedColor,
    darkTheme,
    amoledDarkTheme,
    paletteStyle,
    colorSpec,
    uiStyle,
    dynamicBaseScheme,
    colorContrast,
    seedPaletteStyle,
) {
    createBiliPaiStyleColorScheme(
        seedColor = seedColor,
        darkTheme = darkTheme,
        amoledDarkTheme = amoledDarkTheme,
        paletteStyle = paletteStyle,
        colorSpec = colorSpec,
        uiStyle = uiStyle,
        dynamicBaseScheme = dynamicBaseScheme,
        colorContrast = colorContrast,
        seedPaletteStyle = seedPaletteStyle,
    )
}

fun createBiliPaiStyleColorScheme(
    seedColor: Color,
    darkTheme: Boolean,
    amoledDarkTheme: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpec.SpecVersion,
    uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    dynamicBaseScheme: ColorScheme? = null,
    colorContrast: Contrast = Contrast.Default,
    seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
): ColorScheme {
    // AndroidX already returns the user's final wallpaper-derived light/dark scheme.
    // Re-generating it from resolved roles changes the palette selected in system settings.
    if (dynamicBaseScheme != null) {
        // Wallpaper dynamic colors supply accents, but their surface roles must not
        // replace the globally selected AMOLED black surfaces.
        return if (darkTheme && amoledDarkTheme) {
            if (seedPaletteStyle.enabled) enforceSeedTextContrast(darkenSeedColorScheme(dynamicBaseScheme))
            else applyAmoledSurfaceOverrides(dynamicBaseScheme)
        } else {
            if (seedPaletteStyle.enabled) enforceSeedTextContrast(dynamicBaseScheme) else dynamicBaseScheme
        }
    }

    if (seedPaletteStyle.enabled) {
        return createSeedColorScheme(seedColor, darkTheme, seedPaletteStyle, amoledDarkTheme, colorSpec)
    }

    val scheme = dynamicColorScheme(
        seedColor = seedColor,
        isDark = darkTheme,
        isAmoled = amoledDarkTheme,
        style = paletteStyle,
        specVersion = resolveMaterialPaletteSpec(paletteStyle, colorSpec),
        contrastLevel = colorContrast.value,
    )

    val readableScheme = enforceDynamicTextContrast(scheme)
    // 不再把原始种子 hex 盖进 surfaceTint：tonal elevation 表面（弹窗、菜单等）
    // 会把 surfaceTint 混入容器色，未调和的亮种子会将其染成过饱和色。保留
    // materialkolor 原生调和的 surfaceTint，与壁纸取色路径行为一致。
    return readableScheme
}

@Composable
fun PureBiliBiliTheme(
    uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    amoledDarkTheme: Boolean = false,
    themeColorIndex: Int = 0, //  默认 0 = iOS 蓝色
    md3ColorSource: Md3ColorSource = if (dynamicColor) {
        Md3ColorSource.FOLLOW_WALLPAPER
    } else {
        Md3ColorSource.CUSTOM
    },
    md3CustomColorHex: String = "#007AFF",
    themeRoleOverrides: ThemeRoleOverrides = ThemeRoleOverrides(),
    wallpaperPaletteOverrides: com.android.purebilibili.core.store.WallpaperPaletteOverrides =
        com.android.purebilibili.core.store.WallpaperPaletteOverrides(),
    seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
    colorStyle: PaletteStyle = PaletteStyle.TonalSpot,
    colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    colorContrast: Contrast = Contrast.Default,
    fontSizePreset: AppFontSizePreset = AppFontSizePreset.DEFAULT,
    appFontWeightPreset: AppFontWeightPreset = AppFontWeightPreset.FOLLOW_THEME,
    appFontFileName: String = "",
    appIconStyle: AppIconStyle = AppIconStyle.AUTO,
    appLineIconColor: Int? = null,
    appListItemStyle: AppListItemStyle = AppListItemStyle.AUTO,
    liquidGlassEnabled: Boolean = true,
    themeTransitionEnabled: Boolean = true,
    syncLauncherIcon: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalPlatformContext.current

    val predictiveBackEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context)
            .map { it.predictiveBackEnabled }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = true)

    val isDynamicColorActive = resolveEffectiveDynamicColorEnabled(
        dynamicColorEnabled = resolveMd3DynamicColorEnabled(
            source = md3ColorSource,
            sdkInt = platformSdkInt()
        ),
        amoledDarkTheme = amoledDarkTheme,
        uiStyle = uiStyle
    )
    val shapes = resolveMaterialShapes(uiStyle)
    val appFontFamily by androidx.compose.runtime.produceState<androidx.compose.ui.text.font.FontFamily?>(
        initialValue = cachedStoredAppFontFamily(appFontFileName),
        key1 = context,
        key2 = appFontFileName,
    ) {
        if (appFontFileName.isBlank()) {
            value = null
            return@produceState
        }
        val cached = cachedStoredAppFontFamily(appFontFileName)
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            loadStoredAppFontFamily(context, appFontFileName)
        }
    }
    val materialTypography = resolveMaterialTypography(uiStyle, liquidGlassEnabled)
        .scaled(fontSizePreset.multiplier)
        .withFontFamily(appFontFamily)
        .withFontWeight(appFontWeightPreset.fontWeight)
    val materialMotionScheme = remember(uiStyle) {
        resolveMaterialMotionScheme(uiStyle)
    }
    val miuixTextStyles = remember(uiStyle, fontSizePreset, appFontFamily, appFontWeightPreset) {
        // 液态玻璃仅改光学材质表面；Miuix 与 MD3 在玻璃开启和关闭下均保留各自原生字阶。
        val nativeStyles = if (uiStyle == AppUiStyle.MIUIX) {
            top.yukonga.miuix.kmp.theme.defaultTextStyles()
        } else {
            resolveMaterialTypography(uiStyle).toMiuixTextStyles()
        }
        nativeStyles.scaled(fontSizePreset.multiplier)
            .withFontFamily(appFontFamily)
            .withFontWeight(appFontWeightPreset.fontWeight)
    }
    val systemWallpaperRefreshToken = rememberSystemWallpaperRefreshToken(isDynamicColorActive)
    val wallpaperCompatibility by rememberWallpaperColorCompatibility(isDynamicColorActive, systemWallpaperRefreshToken)
    val compatibilitySeed = wallpaperCompatibility.seed.takeIf { isDynamicColorActive }
    val customPrimaryColor = remember(
        context, md3ColorSource, md3CustomColorHex, themeColorIndex, systemWallpaperRefreshToken, compatibilitySeed,
    ) {
        resolveMd3ThemeSeedColor(
            source = md3ColorSource,
            customColorHex = md3CustomColorHex,
            themeColorIndex = themeColorIndex,
            wallpaperSeed = if (md3ColorSource == Md3ColorSource.WALLPAPER_RETONED) {
                compatibilitySeed ?: readSystemWallpaperSeed(context)
            } else null,
        )
    }
    val dynamicLightBaseScheme = if (
        md3ColorSource == Md3ColorSource.FOLLOW_WALLPAPER &&
        isDynamicColorActive && platformSdkInt() >= 31
    ) {
        // key() only groups composition; it does not cache these resource-backed
        // palettes. A new ColorScheme on each theme frame changes the transition
        // endpoint by identity and can keep the entire app recomposing indefinitely.
        remember(context, systemWallpaperRefreshToken, seedPaletteStyle, compatibilitySeed, colorStyle, colorSpec, colorContrast) {
            if (compatibilitySeed != null) createBiliPaiStyleColorScheme(
                compatibilitySeed, false, false, colorStyle, colorSpec,
                colorContrast = colorContrast, seedPaletteStyle = seedPaletteStyle,
            ) else if (seedPaletteStyle.enabled) readSeedWallpaperColorScheme(context, false)
            else platformDynamicLightColorScheme(context)
        }
    } else {
        null
    }
    val dynamicDarkBaseScheme = if (
        md3ColorSource == Md3ColorSource.FOLLOW_WALLPAPER &&
        isDynamicColorActive && platformSdkInt() >= 31
    ) {
        remember(context, systemWallpaperRefreshToken, seedPaletteStyle, compatibilitySeed, colorStyle, colorSpec, colorContrast) {
            if (compatibilitySeed != null) createBiliPaiStyleColorScheme(
                compatibilitySeed, true, false, colorStyle, colorSpec,
                colorContrast = colorContrast, seedPaletteStyle = seedPaletteStyle,
            ) else if (seedPaletteStyle.enabled) readSeedWallpaperColorScheme(context, true)
            else platformDynamicDarkColorScheme(context)
        }
    } else {
        null
    }
    val lightMaterialScheme = rememberBiliPaiStyleColorScheme(
        seedColor = customPrimaryColor,
        darkTheme = false,
        amoledDarkTheme = false,
        paletteStyle = colorStyle,
        colorSpec = colorSpec,
        uiStyle = uiStyle,
        dynamicBaseScheme = dynamicLightBaseScheme,
        colorContrast = colorContrast,
        seedPaletteStyle = seedPaletteStyle,
    )
    val darkMaterialScheme = rememberBiliPaiStyleColorScheme(
        seedColor = customPrimaryColor,
        darkTheme = true,
        amoledDarkTheme = amoledDarkTheme,
        paletteStyle = colorStyle,
        colorSpec = colorSpec,
        uiStyle = uiStyle,
        dynamicBaseScheme = dynamicDarkBaseScheme,
        colorContrast = colorContrast,
        seedPaletteStyle = seedPaletteStyle,
    )

    val baseThemeRoleOverrides = remember(lightMaterialScheme, darkMaterialScheme, uiStyle, amoledDarkTheme, liquidGlassEnabled) {
        // 高级编辑器从当前材质的实际色板开始，保留背景、文字与控件的配对关系。
        themeRoleOverridesFromSchemes(
            lightMaterialScheme, darkMaterialScheme, uiStyle, amoledDarkTheme, liquidGlassEnabled,
        )
    }
    val effectiveThemeRoleOverrides = remember(md3ColorSource, themeRoleOverrides, uiStyle, baseThemeRoleOverrides, md3CustomColorHex, seedPaletteStyle) {
        // Extended palettes own all generated roles. Saved advanced edits remain
        // available when returning to Standard; no seed/primary rewrite in this mode.
        val effective = resolveEffectiveThemeRoleOverrides(md3ColorSource, themeRoleOverrides)
            .let { if (seedPaletteStyle.enabled) it.copy(enabled = false) else it }
        if (effective.enabled) {
            enableThemeRoleOverrides(effective, baseThemeRoleOverrides, md3CustomColorHex)
        } else effective
    }
    val resolvedLightMaterialScheme = remember(
        lightMaterialScheme, effectiveThemeRoleOverrides, colorStyle, colorSpec, uiStyle,
        liquidGlassEnabled, md3ColorSource, customPrimaryColor, colorContrast, seedPaletteStyle,
    ) {
        resolveConfiguredMaterialScheme(
            lightMaterialScheme, effectiveThemeRoleOverrides, false, colorStyle, colorSpec,
            colorContrast, seedPaletteStyle, md3ColorSource, customPrimaryColor, liquidGlassEnabled, uiStyle,
        )
    }
    val resolvedDarkMaterialScheme = remember(
        darkMaterialScheme, effectiveThemeRoleOverrides, colorStyle, colorSpec, uiStyle,
        liquidGlassEnabled, md3ColorSource, customPrimaryColor, colorContrast, seedPaletteStyle,
    ) {
        resolveConfiguredMaterialScheme(
            darkMaterialScheme, effectiveThemeRoleOverrides, true, colorStyle, colorSpec,
            colorContrast, seedPaletteStyle, md3ColorSource, customPrimaryColor, liquidGlassEnabled, uiStyle,
        )
    }
    val preserveGeneratedPalette = seedPaletteStyle.enabled
    val lightEndpointPalette = remember(
        resolvedLightMaterialScheme, uiStyle, md3ColorSource, amoledDarkTheme,
        wallpaperPaletteOverrides, customPrimaryColor, effectiveThemeRoleOverrides, liquidGlassEnabled, preserveGeneratedPalette,
    ) {
        resolveAppThemeEndpointPalette(
            base = resolvedLightMaterialScheme,
            uiStyle = uiStyle,
            source = md3ColorSource,
            darkTheme = false,
            amoledDarkTheme = false,
            wallpaperOverrides = wallpaperPaletteOverrides,
            customSeed = customPrimaryColor,
            roleOverrides = effectiveThemeRoleOverrides,
            liquidGlassEnabled = liquidGlassEnabled,
            preserveGeneratedPalette = preserveGeneratedPalette,
        )
    }
    val darkEndpointPalette = remember(
        resolvedDarkMaterialScheme, uiStyle, md3ColorSource, amoledDarkTheme,
        wallpaperPaletteOverrides, customPrimaryColor, effectiveThemeRoleOverrides, liquidGlassEnabled, preserveGeneratedPalette,
    ) {
        resolveAppThemeEndpointPalette(
            base = resolvedDarkMaterialScheme,
            uiStyle = uiStyle,
            source = md3ColorSource,
            darkTheme = true,
            amoledDarkTheme = amoledDarkTheme,
            wallpaperOverrides = wallpaperPaletteOverrides,
            customSeed = customPrimaryColor,
            roleOverrides = effectiveThemeRoleOverrides,
            liquidGlassEnabled = liquidGlassEnabled,
            preserveGeneratedPalette = preserveGeneratedPalette,
        )
    }
    // Only immutable settings/resource endpoints enter the transition. Animated frame
    // palettes flow down to components and never become new generation inputs.
    val targetPalette = if (darkTheme) darkEndpointPalette else lightEndpointPalette
    val themeIconPaletteIndex = rememberAppThemeIconPaletteIndex(targetPalette.material.primary)
    if (syncLauncherIcon) {
        SyncAppThemeLauncherIcon(themeIconPaletteIndex)
    }
    val reduceMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    val snapshotTransitionActive = LocalThemeSwitchTransitionController.current?.isTransitionActive == true
    val animatedPalette = rememberAnimatedAppThemePalette(
        target = targetPalette,
        enabled = themeTransitionEnabled && !reduceMotion && !snapshotTransitionActive,
    )
    val materialColorScheme = animatedPalette.material
    val colorSchemeMode = resolveMiuixColorSchemeMode(themeMode, dynamicColor)
    val controller = remember(colorSchemeMode, animatedPalette.miuix, darkTheme) {
        // Both modes expose the already resolved active frame. Letting the controller
        // choose an unanimated endpoint would desynchronize native Miuix and Material.
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            lightColors = animatedPalette.miuix,
            darkColors = animatedPalette.miuix,
            isDark = darkTheme,
        )
    }

    //  [新增] 动态设置状态栏图标颜色
    val themeDefaultLightBars = materialColorScheme.background.luminance() > 0.5f
    PlatformSystemBarsAppearanceEffect(themeDefaultLightBars)

    val platformOverscrollFactory = com.android.purebilibili.core.platform.rememberAppPlatformOverscrollFactory()
    val wallpaperPreviewSchemes = remember(dynamicLightBaseScheme, dynamicDarkBaseScheme) {
        ThemeWallpaperPreviewSchemes(dynamicLightBaseScheme, dynamicDarkBaseScheme)
    }
    CompositionLocalProvider(
        LocalThemeWallpaperPreviewSchemes provides wallpaperPreviewSchemes,
        com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled provides predictiveBackEnabled,
        LocalAppUiStyle provides uiStyle,
        LocalDynamicColorActive provides isDynamicColorActive,
        LocalWallpaperColorCompatibility provides wallpaperCompatibility,
        LocalBaseThemeRoleOverrides provides baseThemeRoleOverrides,
        com.android.purebilibili.core.ui.LocalLiquidControlThemeColor provides animatedPalette.liquidAccent,
        com.android.purebilibili.core.ui.LocalAppLineIconColor provides (appLineIconColor?.let { Color(it) } ?: Color.Unspecified),
        LocalAppIconStyle provides resolveAppIconStyle(
            iconStyle = appIconStyle,
            uiStyle = uiStyle
        ),
        LocalAppListItemStyle provides resolveAppListItemStyle(
            style = appListItemStyle,
            uiStyle = uiStyle
        ),
        LocalAppThemeIconPaletteIndex provides themeIconPaletteIndex,
        LocalAppThemeIconPrimary provides targetPalette.material.primary,
        LocalCornerRadiusScale provides resolveCornerRadiusScale(uiStyle)
    ) {
        MiuixTheme(
            controller = controller,
            textStyles = miuixTextStyles
        ) {
            val miuixIndication = androidx.compose.foundation.LocalIndication.current
            MaterialTheme(
                colorScheme = materialColorScheme,
                typography = materialTypography,
                shapes = shapes,
                motionScheme = materialMotionScheme,
                content = {
                    val materialIndication = androidx.compose.foundation.LocalIndication.current
                    // Both themes are mounted for shared color tokens. Explicitly select
                    // scrolling physics and click indication so MD3 keeps ripple/platform
                    // overscroll while Miuix retains MiuixIndication/MiuixOverscrollFactory.
                    // Glass changes surfaces only; it retains the selected native feedback style.
                    CompositionLocalProvider(
                        androidx.compose.foundation.LocalOverscrollFactory provides
                            if (uiStyle == AppUiStyle.MIUIX) {
                                top.yukonga.miuix.kmp.utils.MiuixOverscrollFactory
                            } else platformOverscrollFactory,
                        androidx.compose.foundation.LocalIndication provides
                            if (uiStyle == AppUiStyle.MIUIX) miuixIndication else materialIndication,
                    ) {
                        com.android.purebilibili.core.ui.ProvideAppContentColors(
                            nativeInteractionColors = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled(uiStyle, liquidGlassEnabled),
                            miuixContentColors = uiStyle == AppUiStyle.MIUIX,
                            content = content,
                        )
                    }
                }
            )
        }
    }
}
