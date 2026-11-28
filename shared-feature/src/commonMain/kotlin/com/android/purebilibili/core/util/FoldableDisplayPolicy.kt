package com.android.purebilibili.core.util


const val LARGE_SCREEN_SMALLEST_WIDTH_DP = 600

enum class AppFoldableDisplayRole {
    Standard,
    Cover,
    Inner,
    UnknownFoldable,
}

enum class AppDisplayNaturalOrientation {
    Portrait,
    Landscape,
    Unknown,
}

enum class AppFoldableDetectionBasis {
    None,
    CurrentFoldingFeature,
    HingeAngleSensor,
    WindowMetricsFallback,
}

data class AppDisplayContext(
    val currentWindowWidthDp: Int,
    val currentWindowHeightDp: Int,
    val maximumWindowWidthDp: Int? = null,
    val maximumWindowHeightDp: Int? = null,
    val displayModeWidthPx: Int? = null,
    val displayModeHeightPx: Int? = null,
    val displayRotation: Int? = null,
    val foldableDisplayRole: AppFoldableDisplayRole = AppFoldableDisplayRole.Standard,
    val naturalOrientation: AppDisplayNaturalOrientation = AppDisplayNaturalOrientation.Unknown,
    val detectionBasis: AppFoldableDetectionBasis = AppFoldableDetectionBasis.None,
    val isInMultiWindowMode: Boolean = false,
    val smallestScreenWidthDp: Int = 0,
    val foldPosture: AppFoldPosture = AppFoldPosture.None,
) {
    val isFoldableCoverWindow: Boolean
        get() = foldableDisplayRole == AppFoldableDisplayRole.Cover

    val isKnownFoldableDevice: Boolean
        get() = foldableDisplayRole != AppFoldableDisplayRole.Standard

    val usesInWindowFullscreen: Boolean
        get() = isFoldableCoverWindow &&
            naturalOrientation == AppDisplayNaturalOrientation.Landscape
}

data class AppDisplayContextInput(
    val currentWindowWidthDp: Int,
    val currentWindowHeightDp: Int,
    val maximumWindowWidthDp: Int? = null,
    val maximumWindowHeightDp: Int? = null,
    val configurationOrientation: Int = 0,
    val displayRotation: Int? = null,
    val displayModeWidthPx: Int? = null,
    val displayModeHeightPx: Int? = null,
    val hasCurrentFoldingFeature: Boolean = false,
    val hasHingeAngleSensor: Boolean = false,
    val isInMultiWindowMode: Boolean = false,
    val smallestScreenWidthDp: Int = 0,
    val foldPosture: AppFoldPosture = AppFoldPosture.None,
)

fun resolveAppDisplayContext(input: AppDisplayContextInput): AppDisplayContext {
    val currentShortSideDp = minOf(
        input.currentWindowWidthDp,
        input.currentWindowHeightDp,
    )
    val maximumShortSideDp = if (
        input.maximumWindowWidthDp != null &&
        input.maximumWindowHeightDp != null
    ) {
        minOf(input.maximumWindowWidthDp, input.maximumWindowHeightDp)
    } else {
        null
    }

    val (role, basis) = when {
        // A FoldingFeature exists only inside the current window, so this is direct evidence
        // that the activity is running on the foldable's inner display.
        input.hasCurrentFoldingFeature ->
            AppFoldableDisplayRole.Inner to AppFoldableDetectionBasis.CurrentFoldingFeature

        // Multi-window bounds do not describe a physical display. Keep the foldable identity,
        // but do not guess cover versus inner from a resized app window.
        input.hasHingeAngleSensor && input.isInMultiWindowMode ->
            AppFoldableDisplayRole.UnknownFoldable to AppFoldableDetectionBasis.HingeAngleSensor

        input.hasHingeAngleSensor && currentShortSideDp < LARGE_SCREEN_SMALLEST_WIDTH_DP ->
            AppFoldableDisplayRole.Cover to AppFoldableDetectionBasis.HingeAngleSensor

        input.hasHingeAngleSensor ->
            AppFoldableDisplayRole.Inner to AppFoldableDetectionBasis.HingeAngleSensor

        // Some vendor builds omit the hinge-angle feature. Retain the existing metrics signal
        // only as a low-confidence, full-window fallback; never use it in multi-window mode.
        !input.isInMultiWindowMode &&
            // 平板内容区可能被系统栏压到 600dp 以下，不能仅凭这个差值推断为外屏。
            input.smallestScreenWidthDp < LARGE_SCREEN_SMALLEST_WIDTH_DP &&
            maximumShortSideDp != null &&
            maximumShortSideDp >= LARGE_SCREEN_SMALLEST_WIDTH_DP &&
            currentShortSideDp < LARGE_SCREEN_SMALLEST_WIDTH_DP ->
            AppFoldableDisplayRole.Cover to AppFoldableDetectionBasis.WindowMetricsFallback

        else -> AppFoldableDisplayRole.Standard to AppFoldableDetectionBasis.None
    }

    return AppDisplayContext(
        currentWindowWidthDp = input.currentWindowWidthDp,
        currentWindowHeightDp = input.currentWindowHeightDp,
        maximumWindowWidthDp = input.maximumWindowWidthDp,
        maximumWindowHeightDp = input.maximumWindowHeightDp,
        displayModeWidthPx = input.displayModeWidthPx,
        displayModeHeightPx = input.displayModeHeightPx,
        displayRotation = input.displayRotation,
        foldableDisplayRole = role,
        naturalOrientation = resolveDisplayNaturalOrientation(
            configurationOrientation = input.configurationOrientation,
            displayRotation = input.displayRotation,
            displayModeWidthPx = input.displayModeWidthPx,
            displayModeHeightPx = input.displayModeHeightPx,
        ),
        detectionBasis = basis,
        isInMultiWindowMode = input.isInMultiWindowMode,
        smallestScreenWidthDp = input.smallestScreenWidthDp,
        foldPosture = input.foldPosture,
    )
}

fun resolveDisplayNaturalOrientation(
    configurationOrientation: Int,
    displayRotation: Int?,
    displayModeWidthPx: Int? = null,
    displayModeHeightPx: Int? = null,
): AppDisplayNaturalOrientation {
    val fromRotation = when (displayRotation) {
        0,
        2 -> when (configurationOrientation) {
            2 -> AppDisplayNaturalOrientation.Landscape
            1 -> AppDisplayNaturalOrientation.Portrait
            else -> AppDisplayNaturalOrientation.Unknown
        }

        1,
        3 -> when (configurationOrientation) {
            2 -> AppDisplayNaturalOrientation.Portrait
            1 -> AppDisplayNaturalOrientation.Landscape
            else -> AppDisplayNaturalOrientation.Unknown
        }

        else -> AppDisplayNaturalOrientation.Unknown
    }

    if (fromRotation != AppDisplayNaturalOrientation.Unknown) {
        return fromRotation
    }

    if (
        displayModeWidthPx != null &&
        displayModeHeightPx != null &&
        displayModeWidthPx > 0 &&
        displayModeHeightPx > 0 &&
        displayModeWidthPx != displayModeHeightPx
    ) {
        return if (displayModeWidthPx > displayModeHeightPx) {
            AppDisplayNaturalOrientation.Landscape
        } else {
            AppDisplayNaturalOrientation.Portrait
        }
    }

    return AppDisplayNaturalOrientation.Unknown
}

fun isLandscapeNaturalDisplay(
    configurationOrientation: Int,
    displayRotation: Int?,
    displayModeWidthPx: Int? = null,
    displayModeHeightPx: Int? = null,
): Boolean = resolveDisplayNaturalOrientation(
    configurationOrientation = configurationOrientation,
    displayRotation = displayRotation,
    displayModeWidthPx = displayModeWidthPx,
    displayModeHeightPx = displayModeHeightPx,
) == AppDisplayNaturalOrientation.Landscape

fun resolveLargeScreenOrFoldableConfiguration(
    smallestScreenWidthDp: Int,
    hasHingeAngleSensor: Boolean,
): Boolean = smallestScreenWidthDp >= LARGE_SCREEN_SMALLEST_WIDTH_DP || hasHingeAngleSensor

expect fun isLargeScreenOrFoldablePlatform(context: com.android.purebilibili.core.platform.PlatformContext): Boolean
