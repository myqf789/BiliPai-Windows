package com.android.purebilibili.core.ui.util

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
actual fun rememberDeviceCornerRadius(defaultRadius: Dp): Dp = defaultRadius

@Composable
actual fun rememberDeviceCornerShape(defaultRadius: Dp): RoundedCornerShape =
    RoundedCornerShape(defaultRadius)
