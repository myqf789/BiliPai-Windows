package com.android.purebilibili.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.PinyinUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OfflineEpisodePickerSheet(
    episodes: List<DownloadTask>,
    allOfflineEpisodes: List<DownloadTask> = episodes,
    currentTaskId: String,
    groupTitle: String,
    onSelectEpisode: (DownloadTask) -> Unit,
    onDeleteEpisode: ((DownloadTask) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var pendingDeleteEpisode by remember { mutableStateOf<DownloadTask?>(null) }
    var showAllLibrary by remember(currentTaskId) { mutableStateOf(false) }
    val hasOtherEpisodes = allOfflineEpisodes.size > episodes.size
    val displayingAll = hasOtherEpisodes && (episodes.size <= 1 || showAllLibrary)
    val activeList = if (displayingAll) allOfflineEpisodes else episodes
    val currentIndex = activeList.indexOfFirst { it.id == currentTaskId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))
    val isCollectionGroup = remember(activeList, displayingAll) {
        displayingAll ||
            activeList.map { it.bvid }.distinct().size > 1 ||
            activeList.any {
                it.groupKey?.let { key ->
                    key.startsWith("season:") ||
                        key.startsWith("collection:") ||
                        key.startsWith("ugc:")
                } == true ||
                    it.isCourse ||
                    it.pgcSeasonId > 0L
            }
    }
    var episodeQuery by remember(currentTaskId) { mutableStateOf("") }
    val filteredEpisodes = remember(activeList, episodeQuery) {
        val trimmed = episodeQuery.trim()
        activeList.mapIndexedNotNull { idx, item ->
            if (
                trimmed.isEmpty() ||
                PinyinUtils.matches(item.title, trimmed) ||
                (!item.episodeLabel.isNullOrBlank() && PinyinUtils.matches(item.episodeLabel, trimmed)) ||
                (!item.groupTitle.isNullOrBlank() && PinyinUtils.matches(item.groupTitle, trimmed)) ||
                item.bvid.contains(trimmed, ignoreCase = true)
            ) {
                idx to item
            } else {
                null
            }
        }
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        useWindowPredictiveBack = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AppText(
                    text = if (displayingAll) "全部本地缓存" else groupTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppContentColors.primaryText(),
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = "${currentIndex + 1}/${activeList.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (episodes.size > 1 && hasOtherEpisodes) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(
                        selected = !showAllLibrary,
                        onClick = { showAllLibrary = false },
                        label = { AppText("当前列表 (${episodes.size})") },
                    )
                    AppFilterChip(
                        selected = showAllLibrary,
                        onClick = { showAllLibrary = true },
                        label = { AppText("全部缓存 (${allOfflineEpisodes.size})") },
                    )
                }
            }
            if (activeList.size > 6) {
                AppLiquidAwareSearchField(
                    query = episodeQuery,
                    onQueryChange = { episodeQuery = it },
                    placeholder = "搜索选集、分 P 或 BV 号",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    filteredEpisodes,
                    key = { _, pair -> pair.second.id },
                    contentType = { _, _ -> "offline_episode" },
                ) { _, (index, item) ->
                    val selected = item.id == currentTaskId
                    val itemTitle = resolveMultiPartRowTitle(item, index, isCollectionGroup = isCollectionGroup)
                    val meta = buildString {
                        append(item.qualityDesc)
                        if (item.duration > 0) {
                            append(" · ")
                            append(FormatUtils.formatDuration(item.duration))
                        }
                        if (item.localSubtitlePaths.isNotEmpty()) append(" · 字幕")
                        if (item.localDanmakuSegmentPaths.isNotEmpty()) append(" · 弹幕")
                        if (item.lastPlaybackPositionMs > 1_000L && !selected) {
                            append(" · 上次看到 ")
                            append(FormatUtils.formatDuration((item.lastPlaybackPositionMs / 1000L).toInt()))
                        }
                    }
                    AppSingleChoiceRow(
                        selected = selected,
                        onClick = { onSelectEpisode(item) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AppText(
                                    text = itemTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) AppContentColors.accent() else AppContentColors.primaryText(),
                                    maxLines = 2,
                                )
                                AppText(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                )
                            }
                            if (!selected && onDeleteEpisode != null) {
                                AppIconButton(
                                    onClick = { pendingDeleteEpisode = item },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "删除此缓存",
                                        tint = AppContentColors.error(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteEpisode?.let { target ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteEpisode = null },
            title = { AppText("删除本地缓存") },
            text = { AppText("确定删除「${target.episodeLabel ?: target.title}」的本地缓存文件吗？") },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        pendingDeleteEpisode = null
                        onDeleteEpisode?.invoke(target)
                    },
                ) {
                    AppText("删除", color = AppContentColors.error())
                }
            },
            dismissButton = {
                AppTextButton(onClick = { pendingDeleteEpisode = null }) {
                    AppText("取消")
                }
            },
        )
    }
}
