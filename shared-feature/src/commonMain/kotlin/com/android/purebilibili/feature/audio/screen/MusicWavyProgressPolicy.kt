package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.theme.AppUiStyle

const val MUSIC_WAVY_AMPLITUDE_DP = 6
const val MUSIC_WAVY_WAVELENGTH_DP = 22
const val MUSIC_WAVY_STROKE_DP = 3
const val MUSIC_WAVY_THUMB_DP = 12

fun shouldAnimateMusicWavyProgress(
    isPlaying: Boolean,
    isDragging: Boolean,
    reduceMotion: Boolean
): Boolean = isPlaying && !isDragging && !reduceMotion

fun shouldUseNativeThemeMusicProgress(
    glassEnabled: Boolean,
    uiStyle: AppUiStyle
): Boolean = !glassEnabled || uiStyle == AppUiStyle.MIUIX

fun shouldUseMusicWavyProgress(
    glassEnabled: Boolean,
    uiStyle: AppUiStyle,
    isPlaying: Boolean,
    isDragging: Boolean,
    reduceMotion: Boolean
): Boolean = !shouldUseNativeThemeMusicProgress(glassEnabled, uiStyle) &&
    shouldAnimateMusicWavyProgress(
        isPlaying = isPlaying,
        isDragging = isDragging,
        reduceMotion = reduceMotion
    )

fun resolveMusicProgressFraction(
    value: Float,
    rangeStart: Float,
    rangeEnd: Float
): Float {
    val span = rangeEnd - rangeStart
    if (span <= 0f) return 0f
    return ((value - rangeStart) / span).coerceIn(0f, 1f)
}

fun resolveMusicProgressValue(
    fraction: Float,
    rangeStart: Float,
    rangeEnd: Float
): Float {
    val clamped = fraction.coerceIn(0f, 1f)
    return rangeStart + (rangeEnd - rangeStart) * clamped
}
