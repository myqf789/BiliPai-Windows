package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.danmaku.engine.DanmakuMaskScaleMode
import com.android.purebilibili.feature.anime4k.gl.Anime4KDisplayScaleMode
import kotlin.math.abs
import kotlin.math.roundToInt

/** Mirrors Media3 AspectRatioFrameLayout.RESIZE_MODE_* without pulling Media3 into commonMain. */
private const val PLAYER_RESIZE_MODE_FIT = 0
private const val PLAYER_RESIZE_MODE_FIXED_WIDTH = 1
private const val PLAYER_RESIZE_MODE_FIXED_HEIGHT = 2
private const val PLAYER_RESIZE_MODE_FILL = 3
private const val PLAYER_RESIZE_MODE_ZOOM = 4

/**
 * 视频比例枚举
 * `resizeMode` 保留给旧偏好映射，真实渲染使用 `playerResizeMode`。
 */
enum class VideoAspectRatio(
    val displayName: String,
    val resizeMode: Int,
    val targetAspectRatio: Float? = null,
    val playerResizeMode: Int = resizeMode,
) {
    FIT("自动", PLAYER_RESIZE_MODE_FIT),
    FILL("裁剪", PLAYER_RESIZE_MODE_ZOOM),
    /**
     * Fixed 16:9 frame: outer viewport is letterboxed to 16:9, content [FIT]s inside.
     * (Using ZOOM would crop non-16:9 sources and look like accidental FILL.)
     */
    RATIO_16_9(
        "16:9",
        PLAYER_RESIZE_MODE_FIXED_WIDTH,
        targetAspectRatio = 16f / 9f,
        playerResizeMode = PLAYER_RESIZE_MODE_FIT,
    ),
    /**
     * Fixed 4:3 frame: outer viewport is letterboxed to 4:3, content [FIT]s inside.
     */
    RATIO_4_3(
        "4:3",
        PLAYER_RESIZE_MODE_FIXED_HEIGHT,
        targetAspectRatio = 4f / 3f,
        playerResizeMode = PLAYER_RESIZE_MODE_FIT,
    ),
    STRETCH("拉伸", PLAYER_RESIZE_MODE_FILL),
    FIT_WIDTH("等宽", 100, playerResizeMode = PLAYER_RESIZE_MODE_FIT),
    FIT_HEIGHT("等高", 101, playerResizeMode = PLAYER_RESIZE_MODE_FIT),
    ORIGINAL("原始", 102, playerResizeMode = PLAYER_RESIZE_MODE_FIT),
    SCALE_DOWN("限制", 103, playerResizeMode = PLAYER_RESIZE_MODE_FIT);

    companion object {
        fun fromResizeMode(mode: Int): VideoAspectRatio {
            return entries.find { it.resizeMode == mode } ?: FIT
        }
    }
}

fun VideoAspectRatio.toDanmakuMaskScaleMode(): DanmakuMaskScaleMode =
    when (this) {
        VideoAspectRatio.FILL -> DanmakuMaskScaleMode.CENTER_CROP
        VideoAspectRatio.STRETCH -> DanmakuMaskScaleMode.FILL
        else -> DanmakuMaskScaleMode.FIT_CENTER
    }

data class VideoViewportLayout(
    val width: Int,
    val height: Int,
)

/** Reference fit choices remain available for portrait and landscape source videos alike. */
fun resolveSafeVideoAspectRatio(
    preferred: VideoAspectRatio,
    @Suppress("UNUSED_PARAMETER") isVerticalVideo: Boolean,
): VideoAspectRatio = preferred

/**
 * 竖屏半屏（非全屏）统一使用 [VideoAspectRatio.FIT] 保持源视频比例；
 * 全屏选择的比例（含「固定全屏画面比例」设置）只在全屏生效，避免退出全屏后
 * 3:4 / 4:3 等非 16:9 视频在半屏容器内被裁切或拉伸，同时保证三材质行为一致。
 */
fun resolvePlayerViewportAspectRatio(
    isFullscreen: Boolean,
    selectedAspectRatio: VideoAspectRatio,
): VideoAspectRatio = if (isFullscreen) selectedAspectRatio else VideoAspectRatio.FIT

/** 交接截图跟随当前视口比例模式，避免横屏截图在竖屏半屏容器内被 FillBounds 拉伸变形。 */
fun resolvePlayerHandoffContentScale(
    aspectRatio: VideoAspectRatio,
): ContentScale = when (aspectRatio) {
    VideoAspectRatio.FILL -> ContentScale.Crop
    VideoAspectRatio.STRETCH -> ContentScale.FillBounds
    VideoAspectRatio.FIT,
    VideoAspectRatio.RATIO_16_9,
    VideoAspectRatio.RATIO_4_3,
    VideoAspectRatio.FIT_WIDTH,
    VideoAspectRatio.FIT_HEIGHT,
    VideoAspectRatio.ORIGINAL,
    VideoAspectRatio.SCALE_DOWN -> ContentScale.Fit
}

fun resolveVideoViewportLayout(
    containerWidth: Int,
    containerHeight: Int,
    aspectRatio: VideoAspectRatio,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
): VideoViewportLayout {
    val safeWidth = containerWidth.coerceAtLeast(1)
    val safeHeight = containerHeight.coerceAtLeast(1)
    if (videoWidth > 0 && videoHeight > 0) {
        val sourceRatio = videoWidth.toDouble() / videoHeight
        when (aspectRatio) {
            VideoAspectRatio.FIT_WIDTH -> return VideoViewportLayout(
                safeWidth,
                (safeWidth / sourceRatio).roundToInt().coerceAtLeast(1),
            )
            VideoAspectRatio.FIT_HEIGHT -> return VideoViewportLayout(
                (safeHeight * sourceRatio).roundToInt().coerceAtLeast(1),
                safeHeight,
            )
            VideoAspectRatio.ORIGINAL -> return VideoViewportLayout(videoWidth, videoHeight)
            VideoAspectRatio.SCALE_DOWN -> {
                val scale = minOf(1.0, safeWidth.toDouble() / videoWidth, safeHeight.toDouble() / videoHeight)
                return VideoViewportLayout(
                    (videoWidth * scale).roundToInt().coerceAtLeast(1),
                    (videoHeight * scale).roundToInt().coerceAtLeast(1),
                )
            }
            else -> Unit
        }
    }
    val targetAspectRatio = aspectRatio.targetAspectRatio
        ?.takeIf { it.isFinite() && it > 0f }
        ?: return VideoViewportLayout(width = safeWidth, height = safeHeight)

    val containerAspectRatio = safeWidth.toFloat() / safeHeight.toFloat()
    return if (containerAspectRatio > targetAspectRatio) {
        VideoViewportLayout(
            width = (safeHeight * targetAspectRatio).roundToInt().coerceIn(1, safeWidth),
            height = safeHeight,
        )
    } else {
        VideoViewportLayout(
            width = safeWidth,
            height = (safeWidth / targetAspectRatio).roundToInt().coerceIn(1, safeHeight),
        )
    }
}

/**
 * Native-size and source-axis modes also need an explicitly sized, centered viewport.
 */
fun shouldUseFillMaxPlayerViewport(aspectRatio: VideoAspectRatio): Boolean {
    return aspectRatio == VideoAspectRatio.FIT || aspectRatio == VideoAspectRatio.FILL ||
        aspectRatio == VideoAspectRatio.STRETCH
}

fun shouldRefreshMeasuredPlayerViewport(
    expectedWidth: Int,
    expectedHeight: Int,
    measuredWidth: Int,
    measuredHeight: Int,
): Boolean {
    if (expectedWidth <= 0 || expectedHeight <= 0) return true
    return expectedWidth != measuredWidth || expectedHeight != measuredHeight
}

/**
 * 优先使用与当前 Compose 视口布局一致的实测像素；若实测值仍停留在切换前的
 * 横屏/竖屏尺寸（或尚未重新测量），改用当前 layout 尺寸，避免把旧全屏尺寸写回小屏 PlayerView。
 */
fun resolveExpectedPlayerViewportSize(
    measuredWidth: Int,
    measuredHeight: Int,
    layoutWidth: Int,
    layoutHeight: Int,
): VideoViewportLayout {
    val hasMeasured = measuredWidth > 0 && measuredHeight > 0
    val hasLayout = layoutWidth > 0 && layoutHeight > 0
    if (hasMeasured && hasLayout) {
        val matchesLayout = abs(measuredWidth - layoutWidth) <= 2 &&
            abs(measuredHeight - layoutHeight) <= 2
        return if (matchesLayout) {
            VideoViewportLayout(measuredWidth, measuredHeight)
        } else {
            VideoViewportLayout(layoutWidth, layoutHeight)
        }
    }
    return if (hasLayout) {
        VideoViewportLayout(layoutWidth, layoutHeight)
    } else {
        VideoViewportLayout(measuredWidth, measuredHeight)
    }
}

/**
 * 为直接绘制到 GL Surface 的视频计算内容视口。
 * PlayerView 会在内部处理 FIT/ZOOM，GL 输出必须显式保持源视频比例。
 */
fun VideoAspectRatio.toAnime4KDisplayScaleMode(): Anime4KDisplayScaleMode {
    return when (this) {
        VideoAspectRatio.FILL -> Anime4KDisplayScaleMode.CROP
        VideoAspectRatio.STRETCH -> Anime4KDisplayScaleMode.STRETCH
        VideoAspectRatio.FIT,
        VideoAspectRatio.FIT_WIDTH,
        VideoAspectRatio.FIT_HEIGHT,
        VideoAspectRatio.ORIGINAL,
        VideoAspectRatio.SCALE_DOWN,
        VideoAspectRatio.RATIO_16_9,
        VideoAspectRatio.RATIO_4_3 -> Anime4KDisplayScaleMode.FIT
    }
}

/**
 * 视频比例选择菜单
 */
@Composable
fun AspectRatioMenu(
    currentRatio: VideoAspectRatio,
    onRatioSelected: (VideoAspectRatio) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    placement: PlayerListPopupPlacement = PlayerListPopupPlacement.END,
    anchorBounds: IntRect? = null,
) {
    PlayerSelectionPopup(
        title = "画面比例",
        showTitle = false,
        onDismissRequest = onDismiss,
        modifier = modifier,
        placement = placement,
        anchorBounds = anchorBounds,
        minWidth = 160.dp,
    ) {
        val options = listOf(
            VideoAspectRatio.STRETCH,
            VideoAspectRatio.FIT,
            VideoAspectRatio.FILL,
            VideoAspectRatio.FIT_WIDTH,
            VideoAspectRatio.FIT_HEIGHT,
            VideoAspectRatio.ORIGINAL,
            VideoAspectRatio.SCALE_DOWN,
            VideoAspectRatio.RATIO_4_3,
            VideoAspectRatio.RATIO_16_9,
        )
        options.forEachIndexed { index, ratio ->
            val selected = ratio == currentRatio
            PlayerSelectionItem(
                modifier = Modifier.playerPopupSelectedOption(selected),
                text = ratio.displayName,
                index = index,
                optionCount = options.size,
                selected = selected,
                enabled = !selected,
                onClick = {
                    onRatioSelected(ratio)
                    onDismiss()
                },
            )
        }
    }
}

/**
 * 比例按钮（用于底部控制栏）
 */
@Composable
fun AspectRatioButton(
    currentRatio: VideoAspectRatio,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppSurface(
        onClick = onClick,
        modifier = modifier,
        shape = AppShapes.container(ContainerLevel.Chip),
        color = Color.Black.copy(alpha = 0.5f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            AppIcon(
                Icons.Outlined.Star,
                contentDescription = "画面比例",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            AppText(
                text = currentRatio.displayName,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
