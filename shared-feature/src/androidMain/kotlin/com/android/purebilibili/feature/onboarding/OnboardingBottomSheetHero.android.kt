package com.android.purebilibili.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.purebilibili.core.ui.LottieUrls

@Composable
actual fun OnboardingHeroVisual(
    pageIndex: Int,
    accentColor: Color,
    modifier: Modifier,
) {
    val context = LocalContext.current
    when (pageIndex) {
        0 -> {
            val welcomeComposition by rememberLottieComposition(
                LottieCompositionSpec.Url("https://assets9.lottiefiles.com/packages/lf20_touohxv0.json")
            )
            val welcomeProgress = animateLottieCompositionAsState(
                composition = welcomeComposition,
                iterations = LottieConstants.IterateForever,
            )
            val iconResId = context.resources.getIdentifier("ic_launcher_3d", "mipmap", context.packageName)
            Box(modifier = modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconResId != 0) {
                        AsyncImage(
                            model = iconResId,
                            contentDescription = "BiliPai",
                            modifier = Modifier.size(84.dp).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                LottieAnimation(
                    composition = welcomeComposition,
                    progress = { welcomeProgress.value },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        1 -> {
            val themeComposition by rememberLottieComposition(LottieCompositionSpec.Url(LottieUrls.THEME_COLORS))
            val themeProgress = animateLottieCompositionAsState(
                composition = themeComposition,
                iterations = LottieConstants.IterateForever,
            )
            Box(modifier = modifier.size(120.dp), contentAlignment = Alignment.Center) {
                LottieAnimation(
                    composition = themeComposition,
                    progress = { themeProgress.value },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        else -> {
            val playComposition by rememberLottieComposition(LottieCompositionSpec.Url(LottieUrls.VIDEO_PLAY))
            val playProgress = animateLottieCompositionAsState(
                composition = playComposition,
                iterations = LottieConstants.IterateForever,
            )
            Box(modifier = modifier.size(120.dp), contentAlignment = Alignment.Center) {
                LottieAnimation(
                    composition = playComposition,
                    progress = { playProgress.value },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
