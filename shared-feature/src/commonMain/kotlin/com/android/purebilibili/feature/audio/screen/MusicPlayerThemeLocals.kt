package com.android.purebilibili.feature.audio.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.calculateContrastRatio

enum class MusicGlassMaterialMode {
    LIQUID,
    FROSTED,
    SURFACE,
}

@Immutable
data class MusicPlayerMaterial(
    val mode: MusicGlassMaterialMode,
    val backdropColor: Color,
    val surfaceColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val borderColor: Color,
    val shadowColor: Color,
    val likeColor: Color,
)

val LocalMusicPlayerMaterial = staticCompositionLocalOf {
    MusicPlayerMaterial(
        mode = MusicGlassMaterialMode.SURFACE,
        backdropColor = Color.Unspecified,
        surfaceColor = Color.Unspecified,
        contentColor = Color.Unspecified,
        accentColor = Color.Unspecified,
        borderColor = Color.Unspecified,
        shadowColor = Color.Unspecified,
        likeColor = Color.Unspecified,
    )
}

/** 当前听视频页前景色（随封面色板明暗切换，保证可读）。 */
val MusicContentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.contentColor

/** 与视频播放器一致的主题强调色（控件高亮、进度、选中态）。 */
val MusicAccentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.accentColor

val MusicLikeColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.likeColor

val MusicShadowColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMusicPlayerMaterial.current.shadowColor

val LocalMusicPlaybackPositionState =
    staticCompositionLocalOf<androidx.compose.runtime.State<Long>?> { null }

/**
 * 听视频/音乐页正文色：按背景亮度在可读 token 间切换，并确保高对比度。
 */
fun resolveMusicPlayerContentColor(
    backgroundColor: Color,
    onLightBackground: Color,
    onDarkBackground: Color,
    lightLuminanceThreshold: Float = 0.45f,
): Color {
    val isLightBackground = backgroundColor.luminance() >= lightLuminanceThreshold
    val target = if (isLightBackground) onLightBackground else onDarkBackground
    val alternate = if (isLightBackground) onDarkBackground else onLightBackground
    val targetContrast = calculateContrastRatio(target, backgroundColor)
    val alternateContrast = calculateContrastRatio(alternate, backgroundColor)
    return if (targetContrast >= alternateContrast) target else alternate
}

private fun Color.luminance(): Float {
    val r = red.toDouble()
    val g = green.toDouble()
    val b = blue.toDouble()
    return (0.2126 * r + 0.7152 * g + 0.0722 * b).toFloat()
}

fun formatMusicTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
}
