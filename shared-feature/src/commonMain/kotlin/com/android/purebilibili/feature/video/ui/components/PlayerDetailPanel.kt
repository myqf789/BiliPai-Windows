package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.AppPopupSurface
import com.android.purebilibili.core.ui.AppPopupSurfaceType
import com.android.purebilibili.core.ui.AppPopupWindowHost
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIconButton as IconButton
import com.android.purebilibili.core.ui.components.appCombinedClickable
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoStatRow
import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText

@Composable
fun PanelAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    PanelAction(icon = icon, label = label, iconModifier = Modifier, onClick = onClick)
}

@Composable
fun PanelAction(
    icon: ImageVector,
    label: String,
    iconModifier: Modifier,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(35.dp)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp).then(iconModifier))
    }
}

/** Ordinary native page surface, independent of the application's Miuix/glass setting. */
@Composable
fun PlayerDetailPanel(
    title: String,
    isFullscreen: Boolean,
    playerBounds: IntRect?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false,
    useGlassSurface: Boolean = false,
    draggable: Boolean = false,
    allowUserDismiss: () -> Boolean = { true },
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    if (!rememberPlayerPopupHostActive(onDismiss)) return
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    val safe = playerPanelSafeWindowBounds()
    val landscape = size.width > size.height
    val compactMaxHeight = if (compactHeight) with(density) { episodeSheetMaxHeight().roundToPx() } else null
    val bounds = resolvePlayerPanelBounds(
        safe, playerBounds, isFullscreen, landscape,
        with(density) { 500.dp.roundToPx() }, maxBottomHeight = compactMaxHeight,
    )
    if (bounds.width <= 0 || bounds.height <= 0) return
    // 底板延伸到窗口底边，列表仍避让导航区；不能把透明导航区留给后面的详情页。
    val windowBounds = if (landscape) bounds else IntRect(bounds.left, bounds.top, bounds.right, size.height)
    val bottomContentInset = with(density) { (windowBounds.bottom - bounds.bottom).coerceAtLeast(0).toDp() }
    val dragEnabled = draggable && isFullscreen && landscape
    // 退出位移包含窗口右侧安全边距，画面和面板一直共用相同的可见边界。
    val dragDistancePx = (size.width - bounds.left).coerceAtLeast(bounds.width)
    val closeProgress = remember(bounds) { mutableFloatStateOf(1f) }
    val dismissAction = remember { mutableStateOf<(() -> Unit)?>(null) }
    ReservePlayerPanelViewport(
        bounds,
        enabled = isFullscreen && landscape,
        dragDistancePx = dragDistancePx,
        closeProgressProvider = { closeProgress.floatValue },
    )
    val provider = remember(windowBounds, landscape) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ) = resolvePlayerPanelPopupPosition(
                windowBounds, windowSize, popupContentSize, bottomAligned = !landscape,
            )
        }
    }
    val surfaceContent: @Composable (requestDismiss: () -> Unit) -> Unit = { requestDismiss ->
        val panelContent: @Composable () -> Unit = {
            Column(
                modifier = modifier
                    // 弹窗在旧系统上可能比宿主窗口小；遵守实际测量约束，避免子项被挤出屏幕。
                    .size(with(density) { windowBounds.width.toDp() }, with(density) { windowBounds.height.toDp() })
                    .clipToBounds()
                    .padding(bottom = bottomContentInset)
                    .semantics { paneTitle = title },
                content = { content(requestDismiss) },
            )
        }
        // 仅玻璃入口显式选择弹窗材质，原生面板保留原有 Surface 与默认参数。
        if (useGlassSurface && LocalAppThemeConfig.current.liquidGlassEnabled) {
            AppPopupSurface(
                type = AppPopupSurfaceType.SHEET,
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                content = panelContent,
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                content = panelContent,
            )
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = { dismissAction.value?.invoke() ?: onDismiss() },
        // 返回由 Popup 自己的窗口回调处理，保留手势进度与取消恢复。
        // 与宿主的 edge-to-edge 窗口使用同一坐标范围，避免系统可见框再次扣除状态栏。
        // 安全区由上面的 bounds/底部内边距处理，绘制边界由面板自身裁剪。
        properties = PopupProperties(focusable = true, clippingEnabled = false, dismissOnBackPress = false),
    ) {
        // 玻璃菜单宿主会填满父约束，必须在宿主外限定面板尺寸，避免 Popup 按整窗大小定位到顶部。
        // 两种材质共用原有面板边界，尺寸遵守 Popup 实际可用空间。
        Box(
            Modifier
                .size(with(density) { windowBounds.width.toDp() }, with(density) { windowBounds.height.toDp() })
                .clipToBounds()
        ) {
            AppPopupWindowHost(enableWindowMaterial = false) {
                PlayerDetailPanelMotion(
                    sidePanel = landscape,
                    dragEnabled = dragEnabled,
                    distancePx = if (landscape) dragDistancePx.toFloat() else (size.height - bounds.top).toFloat(),
                    closeProgress = closeProgress,
                    onDismiss = onDismiss,
                    allowUserDismiss = allowUserDismiss,
                    onDismissAction = { dismissAction.value = it },
                    content = surfaceContent,
                )
            }
        }
    }
}

@Composable
fun PlayerPanelMediaRow(
    title: String,
    cover: String,
    durationSeconds: Long,
    selected: Boolean,
    indexLabel: String = "",
    onCoverLongPress: ((String) -> Unit)? = null,
    accessLabel: String? = null,
    accessEpisode: UgcEpisode? = null,
    expandTitle: Boolean = false,
    metadataText: String? = null,
    durationBesideIndex: Boolean = false,
    partCoverIndex: String? = null,
    episodePresentation: Boolean = false,
    episodePubdate: Long = 0L,
    episodeViewCount: Long? = null,
    episodeDanmakuCount: Long? = null,
    onClick: () -> Unit,
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val durationText = if (durationSeconds > 0) {
        formatEpisodeDurationSeconds(durationSeconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    } else ""
    // 分 P 时长放在编号后；章节、合集等调用方保留原有封面时长位置。
    val indexAndDuration = if (durationBesideIndex) {
        listOf(indexLabel, durationText).filter { it.isNotBlank() }.joinToString("  ")
    } else indexLabel
    // 章节列表按完整标题增高；其他媒体列表继续使用原有两行与固定行高。
    Row(
        Modifier.fillMaxWidth()
            .then(if (expandTitle) Modifier.heightIn(min = 110.dp) else Modifier.height(110.dp))
            .semantics(mergeDescendants = true) { this.selected = selected }
            .appCombinedClickable(
                onClick = onClick,
                onLongClick = if (cover.isNotBlank() && onCoverLongPress != null) ({ onCoverLongPress(cover) }) else null,
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cover.isNotBlank()) Box(
            Modifier
                .then(if (episodePresentation) Modifier.weight(0.67f, fill = false).widthIn(max = 160.dp) else Modifier.width(160.dp))
                .height(100.dp)
        ) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(
                    if (episodePresentation) Modifier.clip(AppShapes.container(ContainerLevel.Chip)) else Modifier
                ),
            )
            if (partCoverIndex != null) Text(
                text = partCoverIndex.removePrefix("P"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.align(Alignment.TopEnd)
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(topEnd = 6.dp, bottomStart = 4.dp))
                    .padding(horizontal = 4.dp),
            )
            if (accessEpisode != null) {
                CollectionAccessBadge(episode = accessEpisode, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            } else {
                CollectionAccessBadge(label = accessLabel, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
            if (!durationBesideIndex && durationText.isNotBlank()) VideoCardCoverDurationText(
                text = durationText,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            )
        }
        if (cover.isBlank() && selected && episodePresentation) {
            Icon(Icons.Default.Equalizer, contentDescription = "正在播放", tint = color, modifier = Modifier.size(16.dp))
        }
        Column(
            modifier = Modifier.weight(1f).then(if (episodePresentation) Modifier.height(100.dp) else Modifier),
            verticalArrangement = if (episodePresentation) Arrangement.Top else Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                maxLines = if (expandTitle) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                modifier = if (episodePresentation) Modifier.weight(1f) else Modifier,
            )
            if (episodePresentation && episodePubdate > 0L) {
                Text(
                    formatEpisodePubdateTimestamp(episodePubdate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (episodePresentation && episodeViewCount != null && episodeViewCount >= 0L) {
                HorizontalVideoStatRow(
                    playText = formatEpisodeStatCount(episodeViewCount),
                    danmakuText = episodeDanmakuCount?.takeIf { it >= 0L }?.let { formatEpisodeStatCount(it) }.orEmpty(),
                )
            }
            if (cover.isBlank()) {
                if (accessEpisode != null) CollectionAccessBadge(episode = accessEpisode)
                else CollectionAccessBadge(label = accessLabel)
            }
            if (!episodePresentation && indexAndDuration.isNotBlank()) Text(indexAndDuration, style = MaterialTheme.typography.bodySmall, color = color)
            if (!metadataText.isNullOrBlank()) Text(
                metadataText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!durationBesideIndex && cover.isBlank() && durationText.isNotBlank()) Text(durationText, style = MaterialTheme.typography.bodySmall)
            if (selected && !episodePresentation) Text("正在播放", style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}
