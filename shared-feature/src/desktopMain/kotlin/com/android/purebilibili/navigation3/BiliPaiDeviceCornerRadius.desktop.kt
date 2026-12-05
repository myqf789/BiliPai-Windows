// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp

@Composable
actual fun rememberDeviceCornerRadius(defaultRadius: Dp): Dp = defaultRadius

@Composable
actual fun rememberWindowCornerRadiiResolver(): (Rect) -> WindowCornerRadii =
    remember { { WindowCornerRadii() } }
