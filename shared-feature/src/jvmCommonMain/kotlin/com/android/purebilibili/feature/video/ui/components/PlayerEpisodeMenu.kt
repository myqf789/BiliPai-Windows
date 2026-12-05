package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appScrollBoundaryHaptics
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppTabRowRole
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.UgcSeason
import kotlinx.coroutines.launch

/** Keep current-video parts separate from a surrounding watch-later/favorite/UP queue. */
@Composable
fun PlayerEpisodeSourceMenu(
    externalPlaylistTitle: String,
    onDismiss: () -> Unit,
    onPartsClick: () -> Unit,
    onExternalPlaylistClick: () -> Unit,
    isFullscreen: Boolean = false,
    anchorBounds: IntRect? = null,
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource? = null,
) {
    PlayerSelectionPopup(
        title = "选集",
        showTitle = false,
        placement = if (anchorBounds != null) PlayerListPopupPlacement.ANCHOR_END
            else if (isFullscreen) PlayerListPopupPlacement.END_BOTTOM else PlayerListPopupPlacement.CENTER,
        anchorBounds = anchorBounds,
        source = source,
        onDismissRequest = onDismiss,
    ) {
        PlayerSelectionItem(
            index = 0, optionCount = 2, text = "分P选集", selected = false,
            onClick = { onDismiss(); onPartsClick() },
        )
        PlayerSelectionItem(
            index = 1, optionCount = 2, text = externalPlaylistTitle, selected = false,
            onClick = { onDismiss(); onExternalPlaylistClick() },
        )
    }
}

/** One bounded lazy viewport in the native page/detail region in every player mode. */
@Composable
fun PlayerEpisodeMenu(
    pages: List<Page>, currentPageIndex: Int, ugcSeason: UgcSeason? = null,
    currentBvid: String = "", currentCid: Long = 0L,
    onDismiss: () -> Unit, onPageSelect: (Int) -> Unit, onEpisodeSelect: ((UgcEpisode) -> Unit)? = null,
    isFullscreen: Boolean = false, playerBounds: IntRect? = null,
    cover: String = "", isReversed: Boolean = false, onReverse: (() -> Unit)? = null,
    isSubscribed: Boolean? = null, onSubscriptionChange: ((Boolean) -> Unit)? = null,
    onCoverLongPress: ((String) -> Unit)? = null,
    inlinePanel: Boolean = false,
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    val content = remember(pages, currentPageIndex, ugcSeason, currentBvid, currentCid) {
        resolvePlayerEpisodeMenuContent(pages, currentPageIndex, ugcSeason, currentBvid, currentCid)
    }
    if (content.sections.isEmpty()) return
    var sectionIndex by remember(content) { mutableIntStateOf(content.currentSectionIndex.coerceAtLeast(0)) }
    val reverseSections = remember(content) { mutableStateMapOf<Int, Boolean>() }
    val reversed = reverseSections[sectionIndex] == true
    val section = content.sections[sectionIndex]
    val entries = remember(section, reversed) {
        val grouped = groupPlayerEpisodeEntries(section.entries)
        if (reversed) grouped.asReversed() else grouped
    }
    fun currentIndex(): Int {
        val current = content.sections.getOrNull(content.currentSectionIndex)?.entries?.getOrNull(content.currentEntryIndex)
        return entries.indexOfFirst { current in it }
    }
    val initialIndex = if (sectionIndex == content.currentSectionIndex) currentIndex().coerceAtLeast(0) else 0
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val scope = rememberCoroutineScope()
    val sortMotionEnabled = isEpisodeSortMotionEnabled()
    var previousReversed by remember(content, sectionIndex) { mutableStateOf(reversed) }
    LaunchedEffect(content, sectionIndex, reversed) {
        val isSortToggle = previousReversed != reversed
        previousReversed = reversed
        val index = if (sectionIndex == content.currentSectionIndex) currentIndex() else 0
        // 首帧与分区切换直接定位，避免与面板入场叠加；用户点击排序时平滑滚动保持当前集可见。
        if (index in entries.indices) {
            if (isSortToggle && sortMotionEnabled) listState.animateScrollToItem(index)
            else listState.scrollToItem(index)
        }
    }
    val playOrderRotation = animateFloatAsState(
        targetValue = if (isReversed) 180f else 0f,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "episode_play_order_rotation",
    )
    val listSortFlipScale = animateFloatAsState(
        targetValue = if (reversed) -1f else 1f,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "episode_list_sort_flip",
    )
    val sortListTransitionModifier = rememberEpisodeSortListTransitionModifier(
        sortKey = reversed,
        scopeKey = content to sectionIndex,
        direction = resolveEpisodeSortTransitionDirection(descending = reversed),
        enabled = sortMotionEnabled,
    )
    PlayerEpisodeSelectionHost(title = if (pages.size > 1) "分P" else "合集", isFullscreen = isFullscreen,
        playerBounds = playerBounds, onDismiss = onDismiss, inlinePanel = inlinePanel) { requestPanelDismiss ->
        Row(Modifier.fillMaxWidth().height(45.dp).horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (pages.size > 1) "分P" else "合集", style = MaterialTheme.typography.titleMedium)
            if (ugcSeason != null && isSubscribed != null && onSubscriptionChange != null) {
                PanelAction(if (isSubscribed) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                    if (isSubscribed) "取消订阅" else "订阅") { onSubscriptionChange(!isSubscribed) }
            }
            PanelAction(Icons.Default.VerticalAlignTop, "跳至顶部") { scope.launch { listState.animateScrollToTop() } }
            PanelAction(Icons.Default.VerticalAlignBottom, "跳至底部") { scope.launch { if (entries.isNotEmpty()) listState.animateScrollToItem(entries.lastIndex) } }
            PanelAction(Icons.Default.MyLocation, "跳至当前") {
                if (content.currentSectionIndex >= 0) {
                    if (sectionIndex != content.currentSectionIndex) sectionIndex = content.currentSectionIndex
                    else scope.launch { val index = currentIndex(); if (index in entries.indices) listState.animateScrollToItem(index) }
                }
            }
            if (onReverse != null && sectionIndex == content.currentSectionIndex) {
                PanelAction(
                    icon = Icons.Default.ArrowUpward,
                    label = if (isReversed) "正序播放" else "倒序播放",
                    onClick = {
                        selectionHaptic(HapticType.LIGHT)
                        onReverse()
                    },
                    iconModifier = if (sortMotionEnabled) {
                        Modifier.graphicsLayer { rotationZ = playOrderRotation.value }
                    } else {
                        Modifier.graphicsLayer { rotationZ = if (isReversed) 180f else 0f }
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            PanelAction(
                icon = Icons.Default.Sort,
                label = if (reversed) "顺序" else "倒序",
                onClick = {
                    selectionHaptic(HapticType.LIGHT)
                    reverseSections[sectionIndex] = !reversed
                },
                iconModifier = if (sortMotionEnabled) {
                    Modifier.graphicsLayer { scaleY = listSortFlipScale.value }
                } else {
                    Modifier.graphicsLayer { scaleY = if (reversed) -1f else 1f }
                },
            )
            PanelAction(Icons.Default.Close, "关闭", requestPanelDismiss)
        }
        com.android.purebilibili.core.ui.components.AppHorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        if (content.sections.size > 1) {
            // 玻璃分区复用共享 dock 与完整槽位指示器，原生保留原有文字轨道。
            if (LocalAppThemeConfig.current.liquidGlassEnabled) {
                AppThemeAdaptiveTabRow(
                    options = content.sections.mapIndexed { index, item ->
                        AppSegmentOption(index, item.title)
                    },
                    selectedValue = sectionIndex,
                    onSelectionChange = { sectionIndex = it },
                    role = AppTabRowRole.SECONDARY,
                    scrollable = true,
                    centerContent = true,
                    liquidGlassAdaptIndicatorToLabel = false,
                    dragSelectionEnabled = true,
                    tapPressRefractionEnabled = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    content.sections.forEachIndexed { index, item ->
                        Text(item.title, color = if (index == sectionIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.appActionClickable { sectionIndex = index }.padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .then(sortListTransitionModifier)
                .appScrollBoundaryHaptics(listState),
            overscrollEffect = null,
            contentPadding = PaddingValues(top = 7.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = entries,
                key = { _, group ->
                    when (val target = group.first().target) {
                        is PlayerEpisodeMenuTarget.Episode -> "ep_${sectionIndex}_${target.episode.id}"
                        is PlayerEpisodeMenuTarget.Part -> "part_${sectionIndex}_${target.pageIndex}"
                    }
                },
                contentType = { _, group -> group.size > 1 },
            ) { _, group ->
                val current = content.sections.getOrNull(content.currentSectionIndex)?.entries?.getOrNull(content.currentEntryIndex)
                val selected = sectionIndex == content.currentSectionIndex && current in group
                val entry = group.first()
                val episode = (entry.target as? PlayerEpisodeMenuTarget.Episode)?.episode
                fun select(part: PlayerEpisodeMenuEntry) {
                    if (part == current) return
                    selectionHaptic(HapticType.LIGHT)
                    requestPanelDismiss()
                    when (val target = part.target) {
                        is PlayerEpisodeMenuTarget.Part -> onPageSelect(target.pageIndex)
                        is PlayerEpisodeMenuTarget.Episode -> onEpisodeSelect?.invoke(target.episode)
                    }
                }
                Column(modifier = episodeSortItemModifier(sortMotionEnabled)) {
                    PlayerPanelMediaRow(
                        title = if (group.size > 1) episode?.title.orEmpty().ifBlank { entry.title } else entry.title,
                        cover = entry.cover.ifBlank { cover },
                        durationSeconds = if (group.size > 1) episode?.arc?.duration?.toLong() ?: entry.durationSeconds else entry.durationSeconds,
                        selected = selected,
                        indexLabel = entry.indexLabel.substringBefore(" · "),
                        partCoverIndex = if (entry.target is PlayerEpisodeMenuTarget.Part) entry.indexLabel else null,
                        episodePresentation = true,
                        episodePubdate = entry.pubdateSeconds,
                        episodeViewCount = entry.viewCount,
                        episodeDanmakuCount = entry.danmakuCount,
                        onCoverLongPress = onCoverLongPress,
                        accessEpisode = episode,
                    ) { if (!selected) select(entry) }
                    if (group.size > 1) Row(Modifier.fillMaxWidth().height(55.dp)
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                        .horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { part ->
                            val active = part == current
                            Text(part.title.substringAfterLast(" · "),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.playerPopupSelectedOption(active).height(45.dp).semantics { this.selected = active }
                                    .appActionClickable { select(part) }.padding(horizontal = 12.dp, vertical = 10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerEpisodeSelectionHost(
    title: String,
    isFullscreen: Boolean,
    playerBounds: IntRect?,
    onDismiss: () -> Unit,
    inlinePanel: Boolean = false,
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    if (inlinePanel) {
        EpisodeSelectionSheet(onDismiss = onDismiss, inlinePanel = true, content = content)
        return
    }
    val window = LocalWindowInfo.current.containerSize
    if (isFullscreen && window.width > window.height) {
        // 横屏全屏沿用播放器侧栏和画面避让；其余入口与合集共用自适应面板。
        PlayerDetailPanel(title, isFullscreen, playerBounds, onDismiss, compactHeight = true, content = content)
    } else {
        val maxHeight = episodeSheetMaxHeight()
        EpisodeSelectionSheet(onDismiss = onDismiss) { requestDismiss ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .semantics { paneTitle = title },
                content = { content(requestDismiss) },
            )
        }
    }
}


