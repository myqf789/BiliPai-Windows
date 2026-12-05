package com.android.purebilibili.feature.home.components

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.iosMorphTween

fun <T> bottomBarDockWidthMotionSpec(): TweenSpec<T> = iosMorphTween(260)

fun <T> bottomBarChromeHeightMotionSpec(): TweenSpec<T> = iosMorphTween(220)

fun <T> bottomBarSearchGapMotionSpec(): TweenSpec<T> = iosMorphTween(240)

fun <T> bottomBarSearchMorphSpring(): SpringSpec<T> = spring(
    dampingRatio = 0.82f,
    stiffness = 360f,
)

fun <T> bottomBarContentVisibilityMotionSpec(): TweenSpec<T> = tween(
    durationMillis = 180,
    easing = AppMotionEasing.M1Standard,
)

fun bottomBarClickPulseMotionSpec(): SpringSpec<Float> = spring(
    dampingRatio = 0.55f,
    stiffness = 700f,
    visibilityThreshold = 0.0001f,
)

fun <T> bottomBarTapReleaseMotionSpec(): TweenSpec<T> = tween(
    durationMillis = 240,
    easing = AppMotionEasing.M1Standard,
)

fun <T> bottomBarSearchHoldMotionSpec(): SpringSpec<T> = spring(
    dampingRatio = 0.62f,
    stiffness = 560f,
)
