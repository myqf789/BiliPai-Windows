package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import top.yukonga.miuix.kmp.blur.ProgressiveBlur

actual fun isOfficialProgressiveBlurSupported(): Boolean = false

@Composable
actual fun rememberOfficialProgressiveTopBlur(
    shape: Shape,
    blurRadiusDp: Float,
    gradient: ProgressiveBlur,
): Modifier? = null
