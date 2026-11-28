// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation3.predictiveback

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import com.android.purebilibili.core.platform.platformFastOutExtraSlowInEasing

val FastOutExtraSlowIn: Easing = platformFastOutExtraSlowInEasing()

val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

fun topProgress(depth: Float): Float = (1f + depth).coerceIn(0f, 1f)

fun coverProgress(depth: Float): Float = depth.coerceIn(0f, 1f)
