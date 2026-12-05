package com.android.purebilibili.feature.bangumi

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.ACCESSIBLE_TEXT_MIN_CONTRAST
import com.android.purebilibili.core.theme.AccessibleContainerColors
import com.android.purebilibili.core.theme.AdaptiveAccentColors
import com.android.purebilibili.core.theme.resolveAccessibleContainerColors
import com.android.purebilibili.core.ui.components.userVipPink
import com.android.purebilibili.core.ui.isAppInDarkTheme

/** Platform-neutral screen orientation targets matching Android ActivityInfo.SCREEN_ORIENTATION_* constants. */
object BangumiScreenOrientation {
    const val UNSPECIFIED: Int = -1
    const val PORTRAIT: Int = 1
    const val SENSOR_LANDSCAPE: Int = 6
}

/** Fixed business colors shared by cover badges and episode labels. */
@Composable
fun bangumiBrandBadgeColors(label: String): AdaptiveAccentColors? {
    val color = when (label.trim()) {
        "会员", "大会员", "会员专享" -> userVipPink()
        "免费", "限免" -> bangumiFreeColor()
        else -> return null
    }
    return AdaptiveAccentColors(color, Color.White)
}

/** 免费与限免使用独立于主题强调色的橙色。 */
@Composable
fun bangumiFreeColor(): Color =
    if (isAppInDarkTheme()) Color(0xFFD66011) else Color(0xFFFF7F24)

/**
 * Cover-corner badges (大会员 / 出品) sit on a small primary fill.
 * Use onPrimary first so light-gold dark-theme skins get a dark label;
 * fall back to black/white by contrast instead of hard-coding either.
 */
fun resolveBangumiCoverBadgeColors(
    primary: Color,
    onPrimary: Color,
    surface: Color,
    onSurface: Color,
): AccessibleContainerColors {
    return resolveAccessibleContainerColors(
        containerColor = primary,
        contentColor = onPrimary,
        backgroundColor = surface,
        fallbackContentColors = listOf(onSurface, Color.Black, Color.White),
        minimumContrast = ACCESSIBLE_TEXT_MIN_CONTRAST,
    )
}

fun resolveBangumiNavigationTitleFontSizeSp(screenWidthDp: Int): Float {
    return if (screenWidthDp >= 380) 22f else 20f
}

fun resolveBangumiTypeTabFontSizeSp(screenWidthDp: Int): Float {
    return if (screenWidthDp >= 380) 16f else 14f
}

fun resolveBangumiPlayerTopControlsPaddingTopDp(
    isFullscreen: Boolean,
    statusBarsInsetDp: Float
): Float {
    return 8f
}

fun resolveBangumiDanmakuTopInsetDp(
    isFullscreen: Boolean,
    statusBarsInsetDp: Float
): Float {
    return if (isFullscreen) 0f else 52f
}

fun resolveBangumiPortraitPlayerContainerTopPaddingDp(
    statusBarsInsetDp: Float
): Float {
    return statusBarsInsetDp.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
}

fun resolveBangumiFullscreen(
    isLandscape: Boolean,
    isTablet: Boolean,
    usesInWindowFullscreen: Boolean,
    userRequestedFullscreen: Boolean,
): Boolean {
    return if (isTablet || usesInWindowFullscreen) {
        userRequestedFullscreen
    } else {
        isLandscape
    }
}

fun resolveBangumiToggleOrientationTarget(
    isFullscreen: Boolean,
    isTablet: Boolean,
    usesInWindowFullscreen: Boolean,
    isInMultiWindowMode: Boolean = false,
): Int? {
    if (usesInWindowFullscreen || (isTablet && isInMultiWindowMode)) return null
    return if (isFullscreen) {
        if (isTablet) BangumiScreenOrientation.UNSPECIFIED
        else BangumiScreenOrientation.PORTRAIT
    } else {
        BangumiScreenOrientation.SENSOR_LANDSCAPE
    }
}

data class BangumiEpisodePreviewWindow(
    val startIndex: Int,
    val endExclusive: Int
)

fun resolveBangumiEpisodePageCount(
    episodeCount: Int,
    episodesPerPage: Int
): Int {
    if (episodeCount <= 0 || episodesPerPage <= 0) return 0
    return (episodeCount + episodesPerPage - 1) / episodesPerPage
}

fun resolveBangumiEpisodePageLabel(
    episodeCount: Int,
    page: Int,
    episodesPerPage: Int,
    descending: Boolean
): String {
    val pageCount = resolveBangumiEpisodePageCount(episodeCount, episodesPerPage)
    if (pageCount == 0) return ""
    val safePage = page.coerceIn(0, pageCount - 1)
    return if (descending) {
        val high = episodeCount - safePage * episodesPerPage
        val low = maxOf(1, high - episodesPerPage + 1)
        "$high-$low"
    } else {
        val low = safePage * episodesPerPage + 1
        val high = minOf(episodeCount, low + episodesPerPage - 1)
        "$low-$high"
    }
}

fun <T> orderBangumiEpisodes(episodes: List<T>, descending: Boolean): List<T> {
    return if (descending) episodes.asReversed() else episodes
}

fun resolveBangumiEpisodePageForOrder(
    episodeCount: Int,
    sourceIndex: Int,
    episodesPerPage: Int,
    descending: Boolean,
): Int {
    if (episodeCount <= 0 || episodesPerPage <= 0 || sourceIndex !in 0 until episodeCount) {
        return 0
    }
    val orderedIndex = if (descending) episodeCount - 1 - sourceIndex else sourceIndex
    return orderedIndex / episodesPerPage
}

fun resolveBangumiEpisodePreviewWindow(
    episodeCount: Int,
    selectedPage: Int,
    episodesPerPage: Int,
    previewCount: Int
): BangumiEpisodePreviewWindow {
    if (episodeCount <= 0 || episodesPerPage <= 0 || previewCount <= 0) {
        return BangumiEpisodePreviewWindow(startIndex = 0, endExclusive = 0)
    }
    val maxPage = (episodeCount - 1) / episodesPerPage
    val safePage = selectedPage.coerceIn(0, maxPage)
    val pageStart = safePage * episodesPerPage
    val pageEnd = minOf(pageStart + episodesPerPage, episodeCount)
    return BangumiEpisodePreviewWindow(
        startIndex = pageStart,
        endExclusive = minOf(pageStart + previewCount, pageEnd)
    )
}
