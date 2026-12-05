package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.components.AppSegmentOption

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.AppIconAppearance
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 *  应用图标设置二级页面
 *  iOS 风格设计优化
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    val context = LocalPlatformContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val iconAppearance by SettingsManager.getAppIconAppearance(context)
        .collectAsStateWithLifecycle(initialValue = AppIconAppearance.FOLLOW_SYSTEM)
    val screenTitle = rememberFeatureString("icon_settings_title")
    val backLabel = rememberFeatureString("common_back")

    val iconGroups = getIconGroups()
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        IconSettingsContent(
            state = state,
            viewModel = viewModel,
            context = context,
            iconGroups = iconGroups,
            iconAppearance = iconAppearance,
        )
    }
}

// 提取 IconOption 和 IconGroup 以便 Content 使用 (如果它们在 Screen 内部定义，需要移出来或传递)
// 原代码中它们是在 Screen 内部定义的。我应该把它们移到顶层或 companion object，或者作为参数传递。
// 为简单起见，我把它们作为参数传递，或者在 Content 内部重新定义（如果有必要）。
// 但最好是把数据定义移出去。
// 不过为了最小化改动，我还是在 Content 重新定义或者接受 pass-in。
// 原代码 line 54-83 定义了数据。
// 我直接把 LazyVerticalGrid 的内容提取到 Content。

@Composable
fun IconSettingsContent(
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    context: PlatformContext,
    iconGroups: List<IconGroup>,
    iconAppearance: AppIconAppearance
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { isVisible = true }
    val contentBottomPadding = resolveBottomSafeAreaPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        extraBottomPadding = 24.dp
    )
    val themeIconIndex = com.android.purebilibili.core.theme.LocalAppThemeIconPaletteIndex.current
    val appearanceFollowSystem = rememberFeatureString("icon_appearance_follow_system")
    val appearanceLight = rememberFeatureString("icon_appearance_light")
    val appearanceDark = rememberFeatureString("icon_appearance_dark")

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 100.dp),
        contentPadding = settingsScrollContentPadding(
            extraTop = 16.dp,
            extraBottom = contentBottomPadding,
            extraHorizontal = 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxSize()
    ) {
            // 提示信息
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .background(AppSurfaceTokens.cardContainer())
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(
                        rememberSettingsVector("ph_info_24", "ms_info_24"),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    AppText(
                        text = rememberFeatureString("icon_settings_apply_notice"),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .background(AppSurfaceTokens.cardContainer())
                ) {
                    SettingsSingleChoicePreference(
                        icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.MAID_ICON_APPEARANCE),
                        title = rememberFeatureString("icon_appearance_title"),
                        subtitle = rememberFeatureString("icon_appearance_summary"),
                        options = listOf(
                            AppSegmentOption(AppIconAppearance.FOLLOW_SYSTEM, appearanceFollowSystem),
                            AppSegmentOption(AppIconAppearance.LIGHT, appearanceLight),
                            AppSegmentOption(AppIconAppearance.DARK, appearanceDark)
                        ),
                        selectedValue = iconAppearance,
                        onSelectionChange = viewModel::setAppIconAppearance
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                BiliPaiIconLiveColorEditor(
                    onApply = viewModel::applyBiliPaiIconColor,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            iconGroups.forEach { group ->
                // 分组标题
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AppText(
                        text = rememberFeatureString(group.titleKey),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp)
                    )
                }

                items(group.icons, key = { it.key }) { option ->
                    val isSelected = state.appIcon == option.key
                    val optionAccessibilityLabel = rememberFeatureString(option.nameKey) + ", " +
                        rememberFeatureString(option.descKey)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Dialog))
                            .clickable {
                                if (!isSelected) {
                                    PlatformToastBridge.show(
                                        context,
                                        featureString("icon_settings_switching", context = context),
                                    )
                                    viewModel.setAppIcon(option.key)
                                }
                            }
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // 图标主体
                            // iOS App Icon 形状: 连续曲率圆角 (Squircle)
                            val iconShape = AppShapes.container(ContainerLevel.Dialog)
                            LauncherIconPreviewImage(
                                iconName = resolveIconOptionPreviewName(option.key, iconAppearance, themeIconIndex),
                                contentDescription = optionAccessibilityLabel,
                                modifier = Modifier
                                    .size(64.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = iconShape,
                                        spotColor = Color.Black.copy(alpha = 0.15f)
                                    )
                                    .clip(iconShape)
                                    .then(
                                        if (isSelected) Modifier.border(
                                            width = 2.dp,
                                            color = AppContentColors.accent(),
                                            shape = iconShape
                                        ) else Modifier
                                    )
                            )

                            // 选中标记 (右下角悬浮)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = scaleOut() + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 6.dp, y = 6.dp)
                            ) {
                                AppIcon(
                                    rememberSettingsVector("ph_check_circle_24", "ms_check_circle_fill_24"),
                                    contentDescription = null,
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(AppSurfaceTokens.cardContainer(), androidx.compose.foundation.shape.CircleShape)
                                        .border(2.dp, AppSurfaceTokens.cardContainer(), androidx.compose.foundation.shape.CircleShape)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AppText(
                            text = rememberFeatureString(option.nameKey),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) AppContentColors.accent()
                                    else AppContentColors.primaryText(),
                            textAlign = TextAlign.Center,
                            maxLines = if (option.key == com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY) 2 else 1,
                        )
                    }
                }
            }
        }
    }
