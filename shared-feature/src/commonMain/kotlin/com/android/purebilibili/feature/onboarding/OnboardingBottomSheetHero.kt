package com.android.purebilibili.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
expect fun OnboardingHeroVisual(
    pageIndex: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
)
