package com.android.purebilibili.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.motion.AppMotionEasing

@Composable
actual fun LottieAnimation(
    url: String,
    modifier: Modifier,
    size: Dp,
    iterations: Int,
    autoPlay: Boolean,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        AdaptiveLoadingIndicator(size = (size * 0.56f).coerceAtLeast(20.dp), strokeWidth = 2.4.dp)
    }
}

@Composable
actual fun SuccessAnimation(
    modifier: Modifier,
    size: Dp,
    onFinished: () -> Unit,
) {
    val latestOnFinished = rememberUpdatedState(onFinished)
    val scale = remember { Animatable(0.72f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 320, easing = AppMotionEasing.M1Standard),
        )
        latestOnFinished.value()
    }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        AppIcon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "完成",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(size * 0.72f)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}
