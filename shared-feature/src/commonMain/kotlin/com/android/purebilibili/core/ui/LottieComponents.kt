// 文件路径: core/ui/LottieComponents.kt
package com.android.purebilibili.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinAnimatedAsset
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.assetPath
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText

/**
 * Lottie 动画加载器 URL 常量
 */
object LottieUrls {
    const val SUCCESS = "https://assets4.lottiefiles.com/packages/lf20_jbrw3hcz.json"
    const val ERROR = "https://assets1.lottiefiles.com/packages/lf20_cr9slsdh.json"
    const val THEME_COLORS = "https://assets5.lottiefiles.com/packages/lf20_jtbfg2nb.json"
    const val VIDEO_PLAY = "https://assets8.lottiefiles.com/packages/lf20_khzniaya.json"
}

const val LOTTIE_ITERATE_FOREVER: Int = Int.MAX_VALUE

/**
 * 通用 Lottie 动画组件
 */
@Composable
expect fun LottieAnimation(
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp,
    iterations: Int = LOTTIE_ITERATE_FOREVER,
    autoPlay: Boolean = true,
)

/**
 * 加载动画组件（按 UI 预设分发：iOS 吉祥物 / MD3 LoadingIndicator / Miuix 进度环）
 */
@Composable
fun LoadingAnimation(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    text: String? = null,
) {
    val uiSkinState = LocalUiSkinState.current
    val skinLoadingPath = uiSkinState.assetPath(UiSkinSurface.LOADING_INDICATOR) {
        it.loadingAnimation ?: it.loadingFrame
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (skinLoadingPath != null) {
            UiSkinAnimatedAsset(
                path = skinLoadingPath,
                size = size,
                contentDescription = "加载中",
            )
        } else {
            AdaptiveLoadingIndicator(
                size = size,
                strokeWidth = 2.4.dp,
            )
        }
        if (text != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppText(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * Theme-aware loading indicator entry used across feature screens.
 */
@Composable
fun CutePersonLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 2.dp,
    size: Dp? = null,
) {
    val uiSkinState = LocalUiSkinState.current
    val skinLoadingPath = uiSkinState.assetPath(UiSkinSurface.LOADING_INDICATOR) {
        it.loadingAnimation ?: it.loadingFrame
    }
    if (skinLoadingPath != null && (size == null || size >= 28.dp)) {
        UiSkinAnimatedAsset(
            path = skinLoadingPath,
            size = size ?: 36.dp,
            contentDescription = "加载中",
            modifier = modifier,
        )
        return
    }
    AdaptiveLoadingIndicator(
        modifier = modifier,
        size = size,
        color = color,
        strokeWidth = strokeWidth,
    )
}

@Composable
fun EmptyState(
    message: String = "暂无内容",
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    ContentStateViewport(
        modifier = modifier.fillMaxWidth().padding(AppSpacingTokens.DoubleExtraLarge),
    ) {
        AppText(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            AppText(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            com.android.purebilibili.core.ui.components.AppTextButton(onClick = onAction) {
                AppText(text = actionText)
            }
        }
    }
}

@Composable
fun ErrorState(
    message: String = "加载失败",
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    ContentStateViewport(
        modifier = modifier.fillMaxWidth().padding(AppSpacingTokens.DoubleExtraLarge),
    ) {
        AppText(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
            AppButton(onClick = onRetry) {
                AppText("重试")
            }
        }
    }
}

/**
 * 成功动画
 */
@Composable
expect fun SuccessAnimation(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    onFinished: () -> Unit = {},
)
