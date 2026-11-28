package com.android.purebilibili.core.ui.effect

import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed

internal data class DesktopLiquidGlassBackgroundPolicy(
    val useTranslucentFrost: Boolean,
    val drawSpecularHighlight: Boolean,
)

/**
 * Win10 低开销液态玻璃背景策略：
 * - 省电纯色模式（关闭液态玻璃）退化为轻量纯色半透明；
 * - 播放或列表滚动冻结模糊录制期间（[recordingAllowed] == false）不绘制动态高光层，零逐帧分配。
 */
internal fun resolveDesktopLiquidGlassBackgroundPolicy(
    liquidGlassEnabled: Boolean,
    recordingAllowed: Boolean,
    refractIntensity: Float,
): DesktopLiquidGlassBackgroundPolicy {
    if (!liquidGlassEnabled) {
        return DesktopLiquidGlassBackgroundPolicy(
            useTranslucentFrost = false,
            drawSpecularHighlight = false,
        )
    }
    return DesktopLiquidGlassBackgroundPolicy(
        useTranslucentFrost = true,
        drawSpecularHighlight = recordingAllowed && refractIntensity > 0.001f,
    )
}

actual fun Modifier.liquidGlassBackground(
    refractIntensity: Float,
    scrollOffsetProvider: () -> Float,
    backgroundColor: Color,
): Modifier = composed {
    val config = LocalAppThemeConfig.current
    val recordingAllowed = LocalChromeBackdropRecordingAllowed.current
    val policy = resolveDesktopLiquidGlassBackgroundPolicy(
        liquidGlassEnabled = config.liquidGlassEnabled,
        recordingAllowed = recordingAllowed,
        refractIntensity = refractIntensity,
    )
    if (!policy.useTranslucentFrost) {
        if (backgroundColor == Color.Transparent) return@composed this
        return@composed this.drawBehind { drawRect(backgroundColor) }
    }
    val tintColor = remember(backgroundColor) {
        if (backgroundColor == Color.Transparent) Color.White.copy(alpha = 0.08f) else backgroundColor
    }
    this.drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        drawRect(tintColor)
        if (policy.drawSpecularHighlight) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = (size.height * 0.45f).coerceAtLeast(1f),
                ),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset.Zero,
                end = Offset(size.width, 0f),
                strokeWidth = 1f,
            )
        }
    }
}
