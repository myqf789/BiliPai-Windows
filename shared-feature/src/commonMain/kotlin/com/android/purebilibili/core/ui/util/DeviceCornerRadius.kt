package com.android.purebilibili.core.ui.util

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
expect fun rememberDeviceCornerRadius(defaultRadius: Dp = 16.dp): Dp

@Composable
expect fun rememberDeviceCornerShape(defaultRadius: Dp = 16.dp): RoundedCornerShape
