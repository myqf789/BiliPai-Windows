// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation3

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class WindowCornerRadii(
    val topLeft: Float = 0f,
    val topRight: Float = 0f,
    val bottomRight: Float = 0f,
    val bottomLeft: Float = 0f,
)

@Composable
expect fun rememberDeviceCornerRadius(defaultRadius: Dp = 0.dp): Dp

@Composable
expect fun rememberWindowCornerRadiiResolver(): (Rect) -> WindowCornerRadii
