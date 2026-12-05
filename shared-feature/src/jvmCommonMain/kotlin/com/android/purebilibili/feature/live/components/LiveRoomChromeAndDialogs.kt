package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ForwardToInbox
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppDurationPicker
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop
import com.android.purebilibili.core.ui.components.LocalAppIconButtonGlassSurfaceProvided
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import com.android.purebilibili.feature.live.AnchorInfo
import com.android.purebilibili.feature.live.LiveDanmakuAdvancedSettings
import com.android.purebilibili.feature.live.LiveDanmakuStyleOption
import com.android.purebilibili.feature.live.LiveRoomTheme
import com.android.purebilibili.feature.live.LiveStatusPalette
import com.android.purebilibili.feature.live.LocalLiveRoomHeaderBackdrop
import com.android.purebilibili.feature.live.resolveLiveBiliPaiRoomColorTokens
import com.android.purebilibili.feature.nearby.LocalNearbyHandoff
import com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED
import com.android.purebilibili.feature.nearby.NEARBY_TITLE
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsAction
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelBody
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelFrame
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelHost
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSectionTitle
import com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSlider
import com.android.purebilibili.feature.video.ui.components.LocalPlayerGlassSettingsSurface
import com.android.purebilibili.feature.video.ui.components.resolveDanmakuSettingsPanelLayoutPolicy
import com.android.purebilibili.feature.video.ui.components.resolvePlayerSleepTimerPresets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun LivePortraitOverlayAppBar(
    roomTitle: String,
    anchorInfo: AnchorInfo,
    subtitle: String,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    onOpenFansPanel: (() -> Unit)?,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onShareToMessage: () -> Unit,
    onOpenBrowser: () -> Unit,
    onlineRankText: String,
    onOpenRank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val roomColorTokens = resolveLiveBiliPaiRoomColorTokens()
    val backIcon = rememberAppBackIcon()
    val glass = LocalAppThemeConfig.current.liquidGlassEnabled
    val headerModifier = modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        .height(56.dp)
        .padding(horizontal = 14.dp)
    val moreSource = rememberAppGlassMenuSource()
    Row(modifier = headerModifier, verticalAlignment = Alignment.CenterVertically) {
        LiveRoomHeaderGlassButton(glass = glass) {
            AppIconButton(
                onClick = onBack,
                modifier = Modifier.size(if (glass) 34.dp else 40.dp),
            ) {
                AppIcon(
                    backIcon,
                    contentDescription = "返回",
                    tint = roomColorTokens.inputOverlayColor,
                )
            }
        }

        Row(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                .clickable(enabled = anchorInfo.uid > 0L) { onUserClick(anchorInfo.uid) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = anchorInfo.face,
                contentDescription = "主播头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(34.dp).clip(CircleShape),
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        anchorInfo.uname.ifBlank { roomTitle },
                        modifier = Modifier.weight(1f, fill = false),
                        color = LiveStatusPalette.MediaContent,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onlineRankText.isNotBlank()) {
                        AppText(
                            onlineRankText,
                            modifier = Modifier.padding(start = 10.dp).clickable(onClick = onOpenRank),
                            color = LiveStatusPalette.MediaContent,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AppText(
                    subtitle,
                    color = LiveStatusPalette.MediaContent.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LiveRoomHeaderGlassButton(
            glass = glass,
            modifier = if (glass) Modifier.appGlassMenuSource(moreSource) else Modifier,
        ) {
            val nearbyHandoff = LocalNearbyHandoff.current
            AppWindowActionMenu(
                compact = glass,
                source = moreSource.takeIf { glass },
                sourceCapturedByParent = glass,
                anchorModifier = Modifier.size(if (glass) 34.dp else 30.dp),
                modifier = Modifier.size(if (glass) 34.dp else 30.dp),
                groups = listOf(
                    buildList {
                        if (nearbyHandoff != null && NEARBY_HANDOFF_ENABLED) {
                            add(
                                AppWindowAction(
                                    label = NEARBY_TITLE,
                                    icon = Icons.Outlined.Devices,
                                    onClick = nearbyHandoff.openDevices,
                                ),
                            )
                        }
                        if (onOpenFansPanel != null) {
                            add(
                                AppWindowAction(
                                    label = "粉丝团",
                                    icon = Icons.Outlined.Groups,
                                    onClick = onOpenFansPanel,
                                ),
                            )
                        }
                        add(
                            AppWindowAction(
                                label = "复制链接",
                                icon = Icons.Outlined.ContentCopy,
                                onClick = onCopyLink,
                            ),
                        )
                        add(
                            AppWindowAction(
                                label = "分享直播间",
                                icon = Icons.Outlined.Share,
                                onClick = onShare,
                            ),
                        )
                        add(
                            AppWindowAction(
                                label = "浏览器打开",
                                icon = Icons.Outlined.OpenInBrowser,
                                onClick = onOpenBrowser,
                            ),
                        )
                        add(
                            AppWindowAction(
                                label = "分享至消息",
                                icon = Icons.AutoMirrored.Outlined.ForwardToInbox,
                                onClick = onShareToMessage,
                            ),
                        )
                    },
                ),
            ) {
                AppIcon(
                    Icons.Filled.MoreVert,
                    contentDescription = "更多直播间操作",
                    tint = roomColorTokens.inputOverlayColor,
                )
            }
        }
    }
}

/** 顶栏只有两个操作键拥有玻璃表面，主播信息区不附加材质或形变。 */
@Composable
fun LiveRoomHeaderGlassButton(
    glass: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!glass) {
        content()
        return
    }
    BottomBarMatchedReusableLiquidDock(
        shape = CircleShape,
        modifier = modifier.size(34.dp),
        backdrop = LocalLiveRoomHeaderBackdrop.current,
        reuseEnabled = true,
        elasticFeedbackEnabled = true,
        useNeutralLiquidContainer = true,
        shellLensIntensity = resolveFloatingDockGeometryScale(34f),
    ) {
        CompositionLocalProvider(
            LocalAppIconButtonGlassSurfaceProvided provides true,
            LocalAppTopBarIconDecorationEnabled provides false,
        ) { content() }
    }
}

@Composable
fun LivePrimaryInteractionPanel(
    compact: Boolean = false,
    isOverlay: Boolean = false,
    selectedTab: Int,
    showSuperChat: Boolean,
    superChatCount: Int,
    onSelectedTab: (Int) -> Unit,
    chatContent: @Composable () -> Unit,
    superChatContent: @Composable () -> Unit,
    persistentFooter: (@Composable () -> Unit)? = null,
) {
    val pagerState = rememberPagerState(
        initialPage = selectedTab.coerceIn(0, if (showSuperChat) 1 else 0),
        pageCount = { if (showSuperChat) 2 else 1 },
    )
    val latestOnSelectedTab by rememberUpdatedState(onSelectedTab)
    val pagerScope = rememberCoroutineScope()
    // 点击 SC 入口与手势翻页共用页码；横竖屏恢复时直接定位。
    LaunchedEffect(selectedTab, showSuperChat, pagerState) {
        val target = selectedTab.coerceIn(0, if (showSuperChat) 1 else 0)
        if (pagerState.currentPage != target) pagerState.scrollToPage(target)
        if (selectedTab != target) latestOnSelectedTab(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { latestOnSelectedTab(it) }
    }
    Column(Modifier.fillMaxSize().background(Color.Transparent)) {
        AppHorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.weight(1f)
                .verticalPriorityHorizontalPagerSwipe(pagerState),
        ) { page ->
            Box(
                Modifier.fillMaxSize().padding(
                    top = if (compact) 0.dp else if (isOverlay) 12.dp else 0.dp,
                    bottom = if (compact) 4.dp else 12.dp,
                ),
            ) {
                if (page == 0) {
                    chatContent()
                    // 紧凑悬浮窗的切换入口位于标题栏，不覆盖消息，也不挤占正文高度。
                    if (!compact && showSuperChat && superChatCount > 0) {
                        AppSurface(
                            onClick = {
                                pagerScope.launch {
                                    pagerState.animateScrollToPage(
                                        1,
                                        animationSpec = androidx.compose.animation.core.tween(200),
                                    )
                                }
                            },
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            AppText(
                                "SC($superChatCount) ›",
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                } else superChatContent()
            }
        }
        persistentFooter?.invoke()
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun LiveDanmakuSettingsDialog(
    uiStyle: AppUiStyle,
    iconStyle: AppIconStyle,
    isFullscreen: Boolean,
    source: AppGlassMenuSource?,
    danmakuEnabled: Boolean,
    displayArea: Float,
    normalFontScale: Float,
    fullscreenFontScale: Float,
    advancedSettings: DanmakuSettings,
    opacity: Float,
    speed: Float,
    allowScroll: Boolean,
    allowTop: Boolean,
    allowBottom: Boolean,
    allowColorful: Boolean,
    superChatEnabled: Boolean,
    onSuperChatEnabledChange: (Boolean) -> Unit,
    superChatPanelEnabled: Boolean,
    onToggleSuperChatPanel: () -> Unit,
    superChatFlashEnabled: Boolean,
    superChatPersistent: Boolean,
    superChatMaxWidthDp: Int,
    superChatOpacity: Float,
    superChatScale: Float,
    keyboardControlsEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    onDisplayAreaSelected: (Float) -> Unit,
    onStylePreview: (LiveDanmakuStyleOption, Float) -> Unit,
    onStyleChanged: (LiveDanmakuStyleOption, Float) -> Unit,
    onMassiveModeChanged: (Boolean) -> Unit,
    onStaticToScrollChanged: (Boolean) -> Unit,
    onFixedVelocityChanged: (Boolean) -> Unit,
    onToggleAllowScroll: () -> Unit,
    onToggleAllowTop: () -> Unit,
    onToggleAllowBottom: () -> Unit,
    onToggleAllowColorful: () -> Unit,
    onToggleSuperChatFlash: () -> Unit,
    onToggleSuperChatPersistent: () -> Unit,
    onToggleKeyboardControls: () -> Unit,
    onOpenBlock: () -> Unit,
    onDismiss: () -> Unit,
) = LiveRoomTheme(uiStyle = uiStyle, iconStyle = iconStyle) {
    var section by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val containerSize = LocalWindowInfo.current.containerSize
    val screenWidthDp = with(density) { containerSize.width.toDp().value.roundToInt() }
    val screenHeightDp = with(density) { containerSize.height.toDp().value.roundToInt() }
    val layoutPolicy = resolveDanmakuSettingsPanelLayoutPolicy(
        isFullscreen = isFullscreen,
        screenWidthDp = screenWidthDp,
        screenHeightDp = screenHeightDp,
    )
    DanmakuSettingsPanelHost(
        isFullscreen = isFullscreen,
        layoutPolicy = layoutPolicy,
        onDismiss = onDismiss,
        source = source,
        uiStyle = uiStyle,
    ) { requestDismiss ->
        DanmakuSettingsPanelFrame(
            layoutPolicy = layoutPolicy,
            containerColor = AppSurfaceTokens.surface(),
        ) {
            // 玻璃页在同一面板内进入和返回；原生材质保留分区栏。
            val glass = LocalPlayerGlassSettingsSurface.current
            val sectionScrollStates = List(3) { rememberScrollState() }
            DanmakuSettingsPanelBody(
                onDismiss = requestDismiss,
                title = if (glass) when (section) {
                    1 -> "弹幕高级设置"
                    2 -> "直播弹幕选项"
                    else -> "弹幕设置"
                } else "弹幕设置",
                onBack = if (glass && section != 0) ({ section = 0 }) else null,
                scrollState = sectionScrollStates[section],
                navigation = {
                    if (!glass) AppThemeAdaptiveTabRow(
                        options = listOf("基础", "样式", "直播").mapIndexed { index, label -> AppSegmentOption(index, label) },
                        selectedValue = section,
                        onSelectionChange = { section = it },
                        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        miuixBackdrop = if (glass) LocalAppGlassMenuBackdrop.current else null,
                        liquidGlassAdaptIndicatorToLabel = !glass,
                    )
                },
            ) {
                when (section) {
                    0 -> {
                        LiveSettingSwitchRow(
                            title = "弹幕显示",
                            checked = danmakuEnabled,
                            onCheckedChange = { onToggleDanmaku() },
                        )
                        LiveDanmakuAreaSelector(
                            currentArea = displayArea,
                            onAreaSelected = onDisplayAreaSelected,
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "普通字号",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = normalFontScale,
                            valueRange = 0.5f..2.5f,
                            steps = 199,
                            defaultValue = DanmakuSettings().fontScale,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.NormalFontScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.NormalFontScale, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "全屏字号",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = fullscreenFontScale,
                            valueRange = 0.5f..2.5f,
                            steps = 199,
                            defaultValue = DanmakuSettings().fontScale,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.FullscreenFontScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.FullscreenFontScale, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "不透明度",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = opacity,
                            valueRange = 0f..1f,
                            steps = 99,
                            defaultValue = DanmakuSettings().opacity,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.Opacity, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.Opacity, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "滚动速度",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = speed,
                            valueRange = 0.5f..3.0f,
                            steps = 249,
                            defaultValue = DanmakuSettings().speed,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.Speed, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.Speed, it) },
                        )
                        AppText("按类型屏蔽", style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppFilterChip(!allowScroll, onToggleAllowScroll, label = { AppText("滚动") })
                            AppFilterChip(!allowTop, onToggleAllowTop, label = { AppText("顶部") })
                            AppFilterChip(!allowBottom, onToggleAllowBottom, label = { AppText("底部") })
                            AppFilterChip(!allowColorful, onToggleAllowColorful, label = { AppText("彩色") })
                        }
                    }
                    1 -> LiveDanmakuAdvancedSettings(
                        settings = advancedSettings,
                        scrollEnabled = false,
                        onStyleChanged = onStyleChanged,
                        onStylePreview = onStylePreview,
                        onMassiveModeChanged = onMassiveModeChanged,
                        onStaticToScrollChanged = onStaticToScrollChanged,
                        onFixedVelocityChanged = onFixedVelocityChanged,
                    )
                    else -> {
                        if (glass) DanmakuSettingsSectionTitle("醒目留言")
                        LiveSettingSwitchRow(
                            title = "显示醒目留言",
                            checked = superChatEnabled,
                            onCheckedChange = onSuperChatEnabledChange,
                        )
                        LiveSettingSwitchRow(
                            title = "聊天区显示 SC 页面",
                            checked = superChatPanelEnabled,
                            onCheckedChange = { onToggleSuperChatPanel() },
                        )
                        LiveSettingSwitchRow(
                            title = "显示 SC 横排和弹窗",
                            checked = superChatFlashEnabled,
                            onCheckedChange = { onToggleSuperChatFlash() },
                        )
                        LiveSettingSwitchRow(
                            title = "SC 卡片常驻显示",
                            checked = superChatPersistent,
                            onCheckedChange = { onToggleSuperChatPersistent() },
                        )
                        LiveSuperChatPreview(
                            maxWidthDp = superChatMaxWidthDp,
                            opacity = superChatOpacity,
                            cardScale = superChatScale,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "SC 详情宽度",
                            valueText = { "${it.roundToInt()} dp" },
                            value = superChatMaxWidthDp.toFloat(),
                            valueRange = 260f..640f,
                            steps = 18,
                            defaultValue = 360f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatWidth, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatWidth, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "SC 不透明度",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = superChatOpacity,
                            valueRange = 0.1f..1f,
                            steps = 17,
                            defaultValue = 1f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatOpacity, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatOpacity, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = "SC 缩放",
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = superChatScale,
                            valueRange = 0.1f..1f,
                            steps = 17,
                            defaultValue = 1f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatScale, it) },
                        )
                        AppTextButton(
                            enabled = superChatMaxWidthDp != 360 || superChatOpacity != 1f || superChatScale != 1f,
                            onClick = {
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatWidth, 360f)
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatOpacity, 1f)
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatScale, 1f)
                            },
                        ) { AppText("恢复 SC 默认样式") }
                        if (glass) DanmakuSettingsSectionTitle("操作")
                        LiveSettingSwitchRow(
                            title = "键盘控制",
                            checked = keyboardControlsEnabled,
                            onCheckedChange = { onToggleKeyboardControls() },
                        )
                        if (keyboardControlsEnabled) {
                            AppText(
                                "Space/K 播放暂停 · F 全屏 · D 弹幕 · M 静音 · 方向键音量 · Q 点赞 · S 截图",
                                color = AppContentColors.secondaryText(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (glass && section == 0) {
                    DanmakuSettingsAction(
                        title = "高级设置",
                        onClick = { section = 1 },
                    )
                    DanmakuSettingsAction(
                        title = "直播弹幕选项",
                        onClick = { section = 2 },
                    )
                }
                DanmakuSettingsAction(
                    title = "屏蔽管理",
                    onClick = onOpenBlock,
                )
            }
        }
    }
}

@Composable
private fun LiveDanmakuAreaSelector(
    currentArea: Float,
    onAreaSelected: (Float) -> Unit,
) {
    DanmakuSettingsSlider(
        label = "显示区域",
        value = currentArea,
        valueRange = 0.25f..1f,
        steps = 2,
        defaultValue = 0.5f,
        valueText = { "${(it * 100).roundToInt()}%" },
        onValuePreview = onAreaSelected,
        onValueChangeFinished = onAreaSelected,
    )
}

@Composable
private fun LiveSettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSpacingTokens.TripleExtraLarge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(title, modifier = Modifier.weight(1f))
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun LivePlayerInfoDialog(
    roomId: Long,
    roomTitle: String,
    currentQuality: String,
    videoFit: String,
    isAudioOnly: Boolean,
    isPlaying: Boolean,
    playUrl: String,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("播放信息") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
                LiveInfoLine("房间", roomId.toString())
                LiveInfoLine("标题", roomTitle.ifBlank { "-" })
                LiveInfoLine("画质", currentQuality)
                LiveInfoLine("画面比例", videoFit)
                LiveInfoLine("播放模式", if (isAudioOnly) "仅音频" else "视频")
                LiveInfoLine("状态", if (isPlaying) "播放中" else "已暂停")
                LiveInfoLine("地址", playUrl.take(96).ifBlank { "-" })
            }
        },
        confirmButton = {
            AppTextButton(onClick = onDismiss) { AppText("关闭") }
        },
    )
}

@Composable
private fun LiveInfoLine(
    label: String,
    value: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        AppText(
            text = label,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.width(
                AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge,
            ),
        )
        AppText(
            text = value,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveShutdownTimerDialog(
    activeTargetMillis: Long?,
    selectedMinutes: Int?,
    exitApp: Boolean,
    onExitAppChange: (Boolean) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var customMinutes by rememberSaveable(selectedMinutes) { mutableIntStateOf(selectedMinutes ?: 30) }
    var editingCustomTime by rememberSaveable { mutableStateOf(false) }
    val remainingSeconds by produceState<Long?>(null, activeTargetMillis) {
        val target = activeTargetMillis
        if (target == null) {
            value = null
            return@produceState
        }
        while (true) {
            val remaining = (target - monotonicElapsedMs()).coerceAtLeast(0L)
            value = (remaining + 999L) / 1_000L
            if (remaining == 0L) break
            delay(minOf(1_000L, remaining))
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("定时关闭") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            ) {
                remainingSeconds?.let { seconds ->
                    val minutes = seconds / 60
                    val secondsWithinMinute = (seconds % 60).toString().padStart(2, '0')
                    AppText("剩余 $minutes:$secondsWithinMinute", color = AppContentColors.accent())
                }
                resolvePlayerSleepTimerPresets(selectedMinutes).forEach { minutes ->
                    val selected = (selectedMinutes ?: 0) == minutes
                    AppSurface(
                        onClick = { onSetMinutes(minutes) },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
                    ) {
                        AppText(
                            text = if (minutes == 0) "禁用" else "${minutes}分钟",
                            modifier = Modifier.padding(
                                horizontal = AppSpacingTokens.Medium,
                                vertical = AppSpacingTokens.Medium,
                            ),
                        )
                    }
                }
                AppTextButton(onClick = { editingCustomTime = !editingCustomTime }) { AppText("自定义") }
                if (editingCustomTime) {
                    AppDurationPicker(
                        minutes = customMinutes,
                        onMinutesChange = { customMinutes = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AppText("倒计时结束")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
                    AppFilterChip(selected = !exitApp, onClick = { onExitAppChange(false) }, label = { AppText("暂停直播") })
                    AppFilterChip(selected = exitApp, onClick = { onExitAppChange(true) }, label = { AppText("退出应用") })
                }
            }
        },
        confirmButton = {
            if (editingCustomTime) {
                AppTextButton(enabled = customMinutes > 0, onClick = { onSetMinutes(customMinutes) }) {
                    AppText("应用")
                }
            }
        },
        dismissButton = { AppTextButton(onClick = onDismiss) { AppText("关闭") } },
    )
}
