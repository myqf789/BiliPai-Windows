package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.blur.ProgressiveBlur

const val OFFICIAL_BACKDROP_MIN_FULL_SDK = 3_700_002

expect fun isOfficialProgressiveBlurSupported(): Boolean

@Composable
expect fun rememberOfficialProgressiveTopBlur(
    shape: androidx.compose.ui.graphics.Shape,
    blurRadiusDp: Float,
    gradient: ProgressiveBlur,
): Modifier?
