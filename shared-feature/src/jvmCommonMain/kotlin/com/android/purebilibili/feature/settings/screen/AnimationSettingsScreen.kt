// 文件路径: feature/settings/AnimationSettingsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.feature.settings.SettingsPlatformHostBridge
import com.android.purebilibili.feature.settings.SettingsPlatformHostBridge.VideoTransitionCapabilitySnapshot
import com.android.purebilibili.feature.settings.featureString
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberRichHapticPatternPerformer
import com.android.purebilibili.feature.settings.screen.FoldableUnfoldDiagnosticsSheet
import com.android.purebilibili.feature.settings.screen.FoldableUnfoldLivePreviewCard
import com.android.purebilibili.feature.settings.screen.rememberFoldableDiagnosticsEntrySubtitle
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.settings.settingItemTitle
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.android.purebilibili.core.theme.*
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_TRANSITION_CUSTOM_MAX_MILLIS
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.share.SettingsShareService
import com.android.purebilibili.feature.settings.share.SettingsShareImportSession
import com.android.purebilibili.feature.settings.share.flattenSettingsShareSections
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_TRANSITION_CUSTOM_MIN_MILLIS
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionSpeed
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.VideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionDurationMillis
import com.android.purebilibili.core.ui.adaptive.toAdaptiveFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.ui.transition.normalizeVideoSharedTransitionCustomDurationMillis
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackExitDirection
import com.android.purebilibili.navigation.resolveVisibleBottomBarItems
import com.android.purebilibili.feature.home.components.resolveBottomBarVisibleItemsForSearchMode
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.animation.rememberEffectiveEntranceMotionSpec
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
private fun localizedAnimationSettingTitle(settingId: String): String {
    val titleKey = when (settingId) {
        "animation.ui_entrance_animation_enabled" -> "animation_title_ui_entrance"
        "animation.foldable_unfold_effect_enabled" -> "animation_title_foldable_unfold"
        "animation.foldable_unfold_effect_intensity" -> "animation_title_foldable_unfold_intensity"
        "animation.foldable_unfold_effect_mode" -> "animation_title_foldable_unfold_mode"
        "animation.foldable_unfold_diagnostics" -> "animation_title_foldable_unfold_diagnostics"
        "animation.global_drag_feedback_enabled" -> "animation_title_drag_feedback"
        "animation.haptic_feedback_enabled" -> "animation_title_haptic"
        HAPTIC_TEXTURE_SETTING_ID -> "animation_title_haptic_texture"
        "animation.global_text_tap_copy_enabled" -> "animation_title_tap_copy"
        "animation.card_animation_enabled" -> "animation_title_card_entrance"
        "animation.card_transition_enabled" -> "animation_title_card_transition"
        "animation.app_navigation_settings.miuix_transition_blur_enabled" -> "animation_title_back_blur"
        "animation.full_screen_swipe_back_enabled" -> "animation_title_fullscreen_swipe_back"
        "animation.skeleton_breathing_enabled" -> "animation_title_skeleton"
        "animation.header_blur_enabled" -> "animation_title_header_blur"
        "animation.progressive_top_blur_enabled" -> "animation_title_progressive_blur"
        "animation.progressive_top_fade_enabled" -> "animation_title_progressive_fade"
        "animation.bottom_bar_blur_enabled" -> "animation_title_bottom_blur"
        else -> return settingItemTitle(settingId)
    }
    return rememberFeatureString(titleKey)
}

/**
 *  动画与效果设置二级页面
 * 管理卡片动画、过渡效果、磨砂效果等
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimationSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    advancedOnly: Boolean = false,
) {
    val context = LocalPlatformContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val screenTitle = if (advancedOnly) {
        rememberFeatureString("animation_glass_advanced_title")
    } else {
        rememberFeatureString("animation_effects_title")
    }
    val backLabel = rememberFeatureString("common_back")
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
        topBarBlurEnabled = state.headerBlurEnabled,
    ) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled) {
            AnimationSettingsContent(
                state = state,
                viewModel = viewModel,
                advancedOnly = advancedOnly,
            )
        }
    }
}

@Composable
fun AnimationSettingsContent(
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    advancedOnly: Boolean = false,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val liquidGlassShareService = remember(context) {
        SettingsShareService(context.appScopeContext())
    }
    var pendingLiquidGlassImport by remember {
        mutableStateOf<SettingsShareImportSession?>(null)
    }
    var isLiquidGlassImporting by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val focusRequest by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    LaunchedEffect(focusRequest?.token, state.hapticFeedbackEnabled) {
        val request = focusRequest ?: return@LaunchedEffect
        if (!state.hapticFeedbackEnabled && (request.settingId == HAPTIC_SCENES_SETTING_ID ||
                request.settingId == HAPTIC_TEXTURE_SETTING_ID ||
                request.settingId?.startsWith("animation.haptic_scene.") == true)) {
            SettingsSearchFocusController.submit(
                target = SettingsSearchTarget.ANIMATION,
                focusId = "animation_page",
                settingId = "animation.haptic_feedback_enabled",
                query = request.query,
            )
        }
    }
    val windowSizeClass = LocalWindowSizeClass.current
    val warningTint = AppContentColors.warning()
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val cardMotionTier = resolveAnimationSettingsCardMotionTier(
        baseTier = deviceUiProfile.motionTier,
        cardAnimationEnabled = state.cardAnimationEnabled
    )
    val motionTierLabel = when (cardMotionTier) {
        MotionTier.Reduced -> rememberFeatureString("animation_motion_tier_reduced")
        MotionTier.Normal -> rememberFeatureString("animation_motion_tier_standard")
        MotionTier.Enhanced -> rememberFeatureString("animation_motion_tier_enhanced")
    }
    val motionTierHint = when (cardMotionTier) {
        MotionTier.Reduced -> rememberFeatureString("animation_motion_tier_reduced_hint")
        MotionTier.Normal -> rememberFeatureString("animation_motion_tier_standard_hint")
        MotionTier.Enhanced -> rememberFeatureString("animation_motion_tier_enhanced_hint")
    }
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val themeConfiguration = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val performRichHaptic = rememberRichHapticPatternPerformer()
    val hapticTexture by remember(context) { SettingsManager.getHapticTexture(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.hapticTexture)
    val isLiquidGlassAvailable = shouldAllowHomeChromeLiquidGlass(platformSdkInt())
    val liquidGlassPreviewImageUri by remember(context) { SettingsManager.getLiquidGlassPreviewImageUri(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val liquidGlassAdvancedSettings = homeConfiguration.liquidGlassAdvancedSettings
    val uiEntranceAnimationEnabled by remember(context) { SettingsManager.getUiEntranceAnimationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.uiEntranceAnimationEnabled)
    val foldableUnfoldAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val foldableUnfoldEffectSupported = com.android.purebilibili.core.ui.foldable.rememberFoldableUnfoldEffectSupported(
        adaptiveInfo = foldableUnfoldAdaptiveInfo,
    )
    val foldableUnfoldEffectEnabled by remember(context) { SettingsManager.getFoldableUnfoldEffectEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val foldableUnfoldEffectIntensity by remember(context) { SettingsManager.getFoldableUnfoldEffectIntensity(context) }
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD
        )
    val foldableUnfoldEffectMode by remember(context) { SettingsManager.getFoldableUnfoldEffectMode(context) }
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO
        )
    var showFoldableDiagnosticsSheet by remember { mutableStateOf(false) }
    val globalDragFeedbackEnabled by remember(context) { SettingsManager.getGlobalDragFeedbackEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = themeConfiguration.globalDragFeedbackEnabled)
    val externalDragShareEnabled by remember(context) { SettingsManager.getExternalDragShareEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val skeletonBreathingEnabled = com.android.purebilibili.core.ui.skeleton.rememberSkeletonBreathingEnabled()
    val appNavigationSettings = rememberSettingsNavigationConfiguration()
    val transitionMethod = homeConfiguration.cardTransitionMethod
    val videoTransitionCapability = remember(context, windowSizeClass, transitionMethod, state.cardTransitionEnabled) {
        SettingsPlatformHostBridge.videoCardTransitionCapabilityProvider?.invoke(context, transitionMethod)
            ?: VideoTransitionCapabilitySnapshot(
                method = transitionMethod,
                available = false,
                configurableBlur = false,
            )
    }
    val systemReduceMotion = rememberSystemReduceMotion()
    val lastTransitionMethod by SettingsPlatformHostBridge.videoCardTransitionLastOpenedMethodFlow.collectAsStateWithLifecycle()
    val transitionMethodStatus = when {
        systemReduceMotion -> rememberFeatureString("animation_card_transition_source_reduced_motion")
        !state.cardTransitionEnabled -> rememberFeatureString("animation_card_transition_method_disabled")
        !videoTransitionCapability.available &&
            transitionMethod != CardTransitionMethod.AUTO &&
            transitionMethod != CardTransitionMethod.STANDARD ->
            rememberFeatureString("animation_card_transition_source_fallback")
        else -> rememberFeatureString(
            "animation_card_transition_method_current",
            rememberFeatureString(cardTransitionMethodLabelKey(videoTransitionCapability.method)),
        )
    }
    val transitionMethodSummary = lastTransitionMethod?.let { last ->
        rememberFeatureString(
            "animation_card_transition_method_status",
            transitionMethodStatus,
            rememberFeatureString(cardTransitionMethodLabelKey(last)),
        )
    } ?: transitionMethodStatus
    val transitionBlurDescription = rememberFeatureString(
        when {
            !videoTransitionCapability.available -> "animation_transition_blur_summary"
            videoTransitionCapability.method == CardTransitionMethod.ANDROID_SHARED ->
                "animation_transition_blur_shared_supported"
            videoTransitionCapability.configurableBlur -> "animation_transition_blur_official_supported"
            else -> "animation_transition_blur_official_system"
        },
    )
    val settingsContainerMorphEnabled = appNavigationSettings.settingsContainerMorphEnabled
    val fullScreenSwipeBackEnabled by remember(context) { SettingsManager.getFullScreenSwipeBackEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val effectiveEntranceSpec = rememberEffectiveEntranceMotionSpec()
    // 开关开着、但有效参数被降级为不动画 → 系统减弱动效在生效。
    val entranceDowngradedBySystem = uiEntranceAnimationEnabled && !effectiveEntranceSpec.animate
    val predictiveBackStyle = remember(appNavigationSettings) {
        BiliPaiPredictiveBackAnimationStyle.fromStorageValue(
            appNavigationSettings.predictiveBackAnimationStyle
        )
    }
    // 设置容器动画两档:容器形变(条目展开为页面)与默认导航转场。
    val settingsContainerMorphOptions = listOf(
        AppSegmentOption(true, rememberFeatureString("animation_settings_container_morph")),
        AppSegmentOption(false, rememberFeatureString("animation_settings_container_default")),
    )
    val predictiveBackStyleOptions = listOf(
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.NONE, rememberFeatureString("animation_back_style_none")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.AOSP, "AOSP"),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.MIUIX, "Miuix"),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SCALE, rememberFeatureString("animation_back_style_scale")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.CLASSIC, rememberFeatureString("animation_back_style_classic")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.FADE, rememberFeatureString("animation_page_fade")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.FADE_IN, rememberFeatureString("animation_page_fade_in")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT, rememberFeatureString("animation_page_right_to_left")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT, rememberFeatureString("animation_page_left_to_right")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.UP_TO_DOWN, rememberFeatureString("animation_page_up_to_down")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.DOWN_TO_UP, rememberFeatureString("animation_page_down_to_up")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.RIGHT_TO_LEFT_FADE, rememberFeatureString("animation_page_right_to_left_fade")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.LEFT_TO_RIGHT_FADE, rememberFeatureString("animation_page_left_to_right_fade")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.ZOOM, rememberFeatureString("animation_page_zoom")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.CIRCULAR_REVEAL, rememberFeatureString("animation_page_circular_reveal")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.IOS, rememberFeatureString("animation_page_ios")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SIZE, rememberFeatureString("animation_page_size")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.SHARED_AXIS, rememberFeatureString("animation_page_shared_axis")),
        AppSegmentOption(BiliPaiPredictiveBackAnimationStyle.NO_TRANSITION, rememberFeatureString("animation_page_instant")),
    )
    val predictiveBackExitDirection = remember(appNavigationSettings.predictiveBackExitDirection) {
        BiliPaiPredictiveBackExitDirection.fromStorageValue(
            appNavigationSettings.predictiveBackExitDirection
        )
    }
    val predictiveBackExitDirectionOptions = listOf(
        AppSegmentOption(BiliPaiPredictiveBackExitDirection.FOLLOW_GESTURE, rememberFeatureString("animation_exit_follow_gesture")),
        AppSegmentOption(BiliPaiPredictiveBackExitDirection.ALWAYS_RIGHT, rememberFeatureString("animation_exit_always_right")),
        AppSegmentOption(BiliPaiPredictiveBackExitDirection.ALWAYS_LEFT, rememberFeatureString("animation_exit_always_left")),
    )
    SettingsSectionFocusEffect(
        listState = listState,
        target = SettingsSearchTarget.ANIMATION,
        sectionKeys = animationSettingsScrollItemKeys(advancedOnly),
        legacyKeys = mapOf(
            SettingsSearchFocusIds.ANIMATION_START to "animation_page_title",
            SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS to "animation_glass_title",
        ),
    )

    EntranceGroup {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = LocalSettingsTopContentPadding.current,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        )
    ) {

            item(key = "animation_glass_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(
                        if (advancedOnly) {
                            rememberFeatureString("animation_glass_advanced_title")
                        } else {
                            rememberFeatureString("animation_glass_section_title")
                        },
                    )
                }
            }
            // 标题负责页面入场，预览和模糊分段随滚动直接显示。
            item(key = "animation_glass", contentType = "settings_preference_group") {
                val liquidControlsUseThemeColor by remember(context) { SettingsManager.getLiquidControlsUseThemeColor(context) }
                    .collectAsStateWithLifecycle(initialValue = themeConfiguration.liquidControlsUseThemeColor)
                val themeSwitchTransitionController = com.android.purebilibili.core.theme.LocalThemeSwitchTransitionController.current
                var liquidGlassSwitchAnchorCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
                AppPreferenceGroup(segment = AppPreferenceGroupSegment.FIRST) {
                    // 液态玻璃总开关唯一入口：独立于 Material 3 / Miuix 底层风格。
                    SettingsItemAnchor("appearance.effective_liquid_glass_enabled") {
                        Box(
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                liquidGlassSwitchAnchorCenter = coordinates.boundsInWindow().center
                            }
                        ) {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.ANDROID_LIQUID_GLASS),
                                title = settingItemTitle("appearance.effective_liquid_glass_enabled"),
                                subtitle = if (isLiquidGlassAvailable) {
                                    rememberFeatureString("appearance_liquid_glass_summary")
                                } else {
                                    rememberFeatureString("appearance_liquid_glass_unsupported")
                                },
                                checked = state.androidNativeLiquidGlassEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled == state.androidNativeLiquidGlassEnabled) return@AppSwitchPreference
                                    val controller = themeSwitchTransitionController
                                    if (controller != null) {
                                        controller.runTransition(anchorInWindow = liquidGlassSwitchAnchorCenter) {
                                            viewModel.toggleAndroidNativeLiquidGlass(enabled)
                                        }
                                    } else {
                                        viewModel.toggleAndroidNativeLiquidGlass(enabled)
                                    }
                                },
                                enabled = isLiquidGlassAvailable,
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                    AppPreferenceDivider()
                    com.android.purebilibili.feature.settings.LiquidGlassScenePreference(
                        enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                    )
                    AppPreferenceDivider()
                    SettingsItemAnchor("appearance.liquid_controls_use_theme_color") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_CONTROLS_THEME_COLOR),
                            title = rememberFeatureString("appearance_liquid_controls_theme_title"),
                            subtitle = rememberFeatureString("appearance_liquid_controls_theme_summary"),
                            checked = liquidControlsUseThemeColor,
                            enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setLiquidControlsUseThemeColor(context, enabled) }
                            },
                        )
                    }
                    AppPreferenceDivider()
                    SettingsItemAnchor("appearance.switch_thumb_mode") {
                        val settingsSwitchesUseGlass = isLiquidGlassAvailable && themeConfiguration.liquidGlassEnabled
                        val switchThumbModeAvailable = isLiquidGlassAvailable && (
                            themeConfiguration.liquidGlassEnabled ||
                                themeConfiguration.playerGlassEnabled ||
                                themeConfiguration.popupGlassEnabled
                            )
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.SWITCH_THUMB_MODE),
                            title = settingItemTitle("appearance.switch_thumb_mode"),
                            subtitle = rememberFeatureString(
                                when {
                                    !isLiquidGlassAvailable -> "appearance_liquid_glass_unsupported"
                                    settingsSwitchesUseGlass -> "appearance_switch_thumb_mode_summary"
                                    else -> "appearance_switch_thumb_mode_settings_scene_summary"
                                },
                            ),
                            options = com.android.purebilibili.core.ui.LiquidSwitchThumbMode.entries.map {
                                AppSegmentOption(it, it.label)
                            },
                            selectedValue = themeConfiguration.liquidSwitchThumbMode,
                            enabled = switchThumbModeAvailable,
                            onSelectionChange = { mode ->
                                scope.launch { SettingsManager.setLiquidSwitchThumbMode(context, mode) }
                            },
                        )
                    }
                    AppPreferenceDivider()
                    SettingsItemAnchor("animation.app_navigation_settings.liquid_indicator_dynamic_length_enabled") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_INDICATOR_DYNAMIC_LENGTH),
                            title = rememberFeatureString("animation_indicator_dynamic_length_title"),
                            subtitle = rememberFeatureString("animation_indicator_dynamic_length_summary"),
                            checked = appNavigationSettings.liquidIndicatorDynamicLengthEnabled,
                            enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setLiquidIndicatorDynamicLengthEnabled(context, enabled) }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                    AppPreferenceDivider()
                    SettingsItemAnchor("animation.app_navigation_settings.liquid_indicator_wobble_enabled") {
                        AppSwitchPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.LIQUID_INDICATOR_WOBBLE),
                            title = rememberFeatureString("animation_indicator_wobble_title"),
                            subtitle = rememberFeatureString("animation_indicator_wobble_summary"),
                            checked = appNavigationSettings.liquidIndicatorWobbleEnabled,
                            enabled = state.androidNativeLiquidGlassEnabled && isLiquidGlassAvailable,
                            onCheckedChange = { enabled ->
                                scope.launch { SettingsManager.setLiquidIndicatorWobbleEnabled(context, enabled) }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
            item(key = ANIMATION_GLASS_PREVIEW, contentType = "settings_preference_group") {
                val previewBottomBarItems = remember(
                    appNavigationSettings.orderedVisibleTabIds,
                    homeConfiguration.isBottomBarSearchEnabled,
                    homeConfiguration.bottomBarSearchLayoutMode,
                ) {
                    resolveBottomBarVisibleItemsForSearchMode(
                        visibleItems = resolveVisibleBottomBarItems(
                            appNavigationSettings.orderedVisibleTabIds
                        ),
                        bottomBarSearchEnabled = homeConfiguration.isBottomBarSearchEnabled,
                        searchLayoutMode = homeConfiguration.bottomBarSearchLayoutMode,
                    )
                }
                val segment = if (advancedOnly) AppPreferenceGroupSegment.LAST else AppPreferenceGroupSegment.MIDDLE
                AppPreferenceGroup(segment = segment) {
                    LiquidGlassAdjustmentPanel(
                        alwaysShowAdvanced = false,
                        persistedProgress = state.liquidGlassProgress,
                        previewImageUri = liquidGlassPreviewImageUri,
                        persistedAdvancedSettings = liquidGlassAdvancedSettings,
                        persistedReadabilityMode = homeConfiguration.liquidGlassReadabilityMode,
                        bottomBarItems = previewBottomBarItems,
                        bottomBarSearchEnabled = state.bottomBarSearchEnabled,
                        onProgressCommitted = viewModel::setLiquidGlassProgress,
                        onPresetCommitted = viewModel::applyLiquidGlassPreset,
                        onPickPreviewImage = {
                            scope.launch {
                                val picked = PlatformFilePicker.pickOpenFile(listOf("image/*")) ?: return@launch
                                val pickedPath = picked.path
                                if (!pickedPath.isNullOrBlank()) {
                                    viewModel.setLiquidGlassPreviewImageUri(pickedPath)
                                }
                            }
                        },
                        onPreviewImageChanged = viewModel::setLiquidGlassPreviewImageUri,
                        advancedSettingSearchToken = focusRequest?.takeIf {
                            it.target == SettingsSearchTarget.ANIMATION && isLiquidGlassAdvancedSetting(it.settingId)
                        }?.token,
                        onAdvancedSettingsCommitted =
                            viewModel::setLiquidGlassAdvancedSettings,
                        onReadabilityModeChanged =
                            viewModel::setLiquidGlassReadabilityMode,
                        onImportSettings = {
                            scope.launch {
                                val picked = PlatformFilePicker.pickOpenFile(
                                    listOf("application/json", "text/json", "text/plain"),
                                ) ?: return@launch
                                isLiquidGlassImporting = true
                                try {
                                    val sessionResult = if (!picked.path.isNullOrBlank()) {
                                        liquidGlassShareService.readLiquidGlassImportSession(picked.path!!)
                                    } else {
                                        val raw = picked.source.readBytes()?.toString(Charsets.UTF_8)
                                        if (raw != null) {
                                            liquidGlassShareService.readLiquidGlassImportSessionFromJson(raw)
                                        } else {
                                            Result.failure(
                                                IllegalStateException(
                                                    featureString("animation_glass_import_read_failed", context = context),
                                                ),
                                            )
                                        }
                                    }
                                    sessionResult
                                        .onSuccess { pendingLiquidGlassImport = it }
                                        .onFailure { error ->
                                            PlatformToastBridge.show(
                                                context,
                                                error.message ?: featureString(
                                                    "animation_glass_import_read_failed",
                                                    context = context,
                                                ),
                                            )
                                        }
                                } finally {
                                    isLiquidGlassImporting = false
                                }
                            }
                        },
                        isImportingSettings = isLiquidGlassImporting,
                        onShareSettings = {
                            scope.launch {
                                liquidGlassShareService
                                    .createLiquidGlassShareFile()
                                    .onSuccess { shareFile ->
                                        val shared = PlatformShareBridge.shareFile(
                                            context = context,
                                            filePath = shareFile.absolutePath,
                                            mimeType = "application/json",
                                            title = featureString("animation_glass_share_title", context = context),
                                        )
                                        if (!shared) {
                                            PlatformToastBridge.show(
                                                context,
                                                featureString("animation_glass_share_failed", context = context),
                                            )
                                        }
                                    }
                                    .onFailure { error ->
                                        PlatformToastBridge.show(
                                            context,
                                            error.message ?: featureString(
                                                "animation_glass_export_failed",
                                                context = context,
                                            ),
                                        )
                                    }
                            }
                        },
                    )
                }
            }
            if (!advancedOnly) {
                item(key = ANIMATION_GLASS_HEADER, contentType = "settings_preference_group") {
                    val progressiveBlurRenderer = if (com.android.purebilibili.feature.home.components.isOfficialProgressiveBlurSupported()) {
                        com.android.purebilibili.core.ui.blur.LocalProgressiveBlurRenderer.current
                    } else {
                        val savedRenderer by remember(context) {
                            com.android.purebilibili.core.store.home.LiquidGlassSettingsStore.observeProgressiveBlurRenderer(context)
                        }.collectAsStateWithLifecycle(
                            initialValue = com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.MIUIX,
                        )
                        savedRenderer
                    }
                    AppPreferenceGroup(segment = AppPreferenceGroupSegment.MIDDLE) {
                        // 磨砂效果 (始终显示)
                        SettingsItemAnchor("animation.header_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.TOP_BAR_BLUR),
                                title = localizedAnimationSettingTitle("animation.header_blur_enabled"),
                                subtitle = rememberFeatureString("animation_header_blur_summary"),
                                checked = state.headerBlurEnabled,
                                onCheckedChange = { viewModel.toggleHeaderBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.progressive_top_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_TOP_BLUR),
                                title = localizedAnimationSettingTitle("animation.progressive_top_blur_enabled"),
                                subtitle = rememberFeatureString("animation_progressive_blur_summary"),
                                checked = state.progressiveTopBlurEnabled,
                                onCheckedChange = { viewModel.toggleProgressiveTopBlur(it) },
                                titleTrailingContent = {
                                    ProgressiveBlurComparisonPreviewEntry(liquidGlassAdvancedSettings)
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor(PROGRESSIVE_BLUR_RENDERER_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_BLUR_RENDERER),
                                title = settingItemTitle(PROGRESSIVE_BLUR_RENDERER_SETTING_ID, context),
                                subtitle = if (!state.progressiveTopBlurEnabled) {
                                    "开启顶栏渐进模糊后生效"
                                } else {
                                    rememberFeatureString(
                                        if (com.android.purebilibili.feature.home.components.isOfficialProgressiveBlurSupported()) {
                                            "animation_progressive_renderer_summary"
                                        } else {
                                            "animation_progressive_renderer_fallback_summary"
                                        },
                                    )
                                },
                                options = listOf(
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.MIUIX,
                                        "Miuix",
                                        description = rememberFeatureString("animation_progressive_renderer_miuix_description"),
                                    ),
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.ANDROID,
                                        rememberFeatureString("animation_progressive_renderer_android"),
                                        description = rememberFeatureString("animation_progressive_renderer_android_description"),
                                    ),
                                ),
                                selectedValue = progressiveBlurRenderer,
                                enabled = state.progressiveTopBlurEnabled,
                                onSelectionChange = { renderer ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.home.LiquidGlassSettingsStore
                                            .setProgressiveBlurRenderer(context, renderer)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.progressive_top_fade_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESSIVE_TOP_FADE),
                                title = localizedAnimationSettingTitle("animation.progressive_top_fade_enabled"),
                                subtitle = rememberFeatureString("animation_progressive_fade_summary"),
                                checked = state.progressiveTopFadeEnabled,
                                onCheckedChange = { viewModel.toggleProgressiveTopFade(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
                item(key = ANIMATION_GLASS_SURFACES, contentType = "settings_preference_group") {
                    val videoTransitionRealtimeBlurEnabled by remember(context) { SettingsManager.getVideoTransitionRealtimeBlurEnabled(context) }
                        .collectAsStateWithLifecycle(initialValue = false)
                    val homeCardFrostedGlassEnabled = homeConfiguration.homeCardFrostedGlassEnabled
                    AppPreferenceGroup(segment = AppPreferenceGroupSegment.LAST) {
                        SettingsItemAnchor("animation.bottom_bar_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_BAR_BLUR),
                                title = localizedAnimationSettingTitle("animation.bottom_bar_blur_enabled"),
                                subtitle = rememberFeatureString("animation_bottom_blur_summary"),
                                checked = state.bottomBarBlurEnabled,
                                onCheckedChange = { viewModel.toggleBottomBarBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        // 页面与卡片材质模糊共用此分组。
                        AppPreferenceDivider()
                        SettingsItemAnchor("appearance.home_card_frosted_glass_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_INFO_GLASS),
                                title = settingItemTitle("appearance.home_card_frosted_glass_enabled"),
                                subtitle = if (homeCardFrostedGlassEnabled) {
                                    rememberFeatureString("appearance_wallpaper_card_blur_on")
                                } else {
                                    rememberFeatureString("appearance_wallpaper_card_blur_off")
                                },
                                checked = homeCardFrostedGlassEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setHomeCardFrostedGlassEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.video_transition_realtime_blur_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.WALLPAPER_EFFECT),
                                title = localizedAnimationSettingTitle("animation.video_transition_realtime_blur_enabled"),
                                subtitle = transitionBlurDescription,
                                checked = videoTransitionRealtimeBlurEnabled,
                                onCheckedChange = { viewModel.toggleVideoTransitionRealtimeBlur(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }

                        // 模糊强度（仅在任意模糊开启时显示）
                        if (state.headerBlurEnabled || state.progressiveTopBlurEnabled || state.bottomBarBlurEnabled) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.blur_intensity") {
                                BlurIntensitySelector(
                                    selectedIntensity = state.blurIntensity,
                                    onIntensityChange = { viewModel.setBlurIntensity(it) }
                                )
                            }
                        }
                    }
                }
            //  过渡动画
            item(key = "animation_card_title") {
                Box(modifier = Modifier.entrance()) {
                    SettingsCardPreviewGroupHeader(
                        enabledStates = mapOf(
                            SettingsFeaturePreview.CARD_ENTRANCE to state.cardAnimationEnabled,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "animation_card") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                            SettingsItemAnchor("animation.card_animation_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_ENTRANCE_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.card_animation_enabled"),
                                subtitle = rememberFeatureString("animation_card_entrance_summary"),
                                checked = state.cardAnimationEnabled,
                                onCheckedChange = { viewModel.toggleCardAnimation(it) },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.card_transition_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.card_transition_enabled"),
                                subtitle = rememberFeatureString("animation_card_transition_summary"),
                                checked = state.cardTransitionEnabled,
                                onCheckedChange = { enabled -> viewModel.toggleCardTransition(enabled) },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor(CARD_TRANSITION_METHOD_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_TRANSITION_METHOD),
                                title = rememberFeatureString("animation_card_transition_method_title"),
                                subtitle = transitionMethodSummary,
                                options = CardTransitionMethod.entries.map { method ->
                                    AppSegmentOption(
                                        value = method,
                                        label = rememberFeatureString(cardTransitionMethodLabelKey(method)),
                                        description = when (method) {
                                            CardTransitionMethod.AUTO -> rememberFeatureString("animation_card_transition_method_auto_summary")
                                            CardTransitionMethod.XIAOMI_ROUNDED -> rememberFeatureString("animation_card_transition_method_xiaomi_summary")
                                            CardTransitionMethod.ANDROID_SHARED -> rememberFeatureString("animation_card_transition_method_android_shared_summary")
                                            else -> null
                                        },
                                    )
                                },
                                selectedValue = transitionMethod,
                                onSelectionChange = { method ->
                                    scope.launch { SettingsManager.setCardTransitionMethod(context, method) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor(CARD_REMOVAL_DISSOLVE_SETTING_ID) {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CARD_REMOVAL_DISSOLVE),
                                title = rememberFeatureString("animation_card_removal_dissolve_title"),
                                subtitle = rememberFeatureString("animation_card_removal_dissolve_summary"),
                                options = CardRemovalDissolveMode.entries.map { mode ->
                                    AppSegmentOption(mode, rememberFeatureString(cardRemovalDissolveModeLabelKey(mode)))
                                },
                                selectedValue = rememberSettingsHomeConfiguration().cardRemovalDissolveMode,
                                onSelectionChange = { mode ->
                                    scope.launch {
                                        SettingsManager.setCardRemovalDissolveMode(context, mode)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()

                        SettingsItemAnchor("animation.app_navigation_settings.settings_container_morph_enabled") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_CONTAINER_MORPH),
                                title = rememberFeatureString("animation_settings_container_title"),
                                subtitle = rememberFeatureString("animation_settings_container_summary"),
                                options = settingsContainerMorphOptions,
                                selectedValue = settingsContainerMorphEnabled,
                                onSelectionChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setSettingsContainerMorphEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.predictive_back_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK_GESTURE),
                                title = settingItemTitle("animation.predictive_back_enabled"),
                                subtitle = rememberFeatureString("animation_predictive_back_summary"),
                                checked = appNavigationSettings.predictiveBackEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { SettingsManager.setPredictiveBackEnabled(context, enabled) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.page_transition_style") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK),
                                title = rememberFeatureString("animation_back_title"),
                                subtitle = rememberFeatureString("animation_back_summary"),
                                options = predictiveBackStyleOptions,
                                selectedValue = predictiveBackStyle,
                                onSelectionChange = { style ->
                                    scope.launch {
                                        SettingsManager.setPredictiveBackAnimationStyle(
                                            context,
                                            style.storageValue,
                                        )
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        if (predictiveBackStyle == BiliPaiPredictiveBackAnimationStyle.MIUIX) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.back_preview_progress") {
                                AppSliderDialogPreference(
                                    title = rememberFeatureString("animation_back_preview_title"),
                                    subtitle = rememberFeatureString("animation_back_preview_summary"),
                                    value = appNavigationSettings
                                        .miuixPredictiveBackMaxProgressPercent
                                        .toFloat(),
                                    onValueChange = { value ->
                                        scope.launch {
                                            SettingsManager.setMiuixPredictiveBackMaxProgressPercent(
                                                context,
                                                value.roundToInt(),
                                            )
                                        }
                                    },
                                    valueRange = 0f..100f,
                                    steps = 99,
                                    valueFormatter = { value -> "${value.roundToInt()}%" },
                                )
                            }
                        }
                        if (predictiveBackStyle != BiliPaiPredictiveBackAnimationStyle.NONE) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.app_navigation_settings.miuix_transition_blur_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(
                                        SettingsIconRole.MIUIX_TRANSITION_BLUR
                                    ),
                                    title = localizedAnimationSettingTitle("animation.app_navigation_settings.miuix_transition_blur_enabled"),
                                    subtitle = if (appNavigationSettings.miuixTransitionBlurEnabled) {
                                        rememberFeatureString("animation_back_blur_on")
                                    } else {
                                        rememberFeatureString("animation_back_blur_off")
                                    },
                                    checked = appNavigationSettings.miuixTransitionBlurEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            SettingsManager.setMiuixTransitionBlurEnabled(
                                                context,
                                                enabled,
                                            )
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        if (predictiveBackStyle == BiliPaiPredictiveBackAnimationStyle.SCALE) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.back_exit_direction") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.EXIT_DIRECTION),
                                    title = rememberFeatureString("animation_exit_direction_title"),
                                    subtitle = rememberFeatureString("animation_exit_direction_summary"),
                                    options = predictiveBackExitDirectionOptions,
                                    selectedValue = predictiveBackExitDirection,
                                    onSelectionChange = { direction ->
                                        scope.launch {
                                            SettingsManager.setPredictiveBackExitDirection(
                                                context,
                                                direction.storageValue,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.full_screen_swipe_back_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_SWIPE_BACK),
                                title = localizedAnimationSettingTitle("animation.full_screen_swipe_back_enabled"),
                                subtitle = if (fullScreenSwipeBackEnabled) {
                                    rememberFeatureString("animation_fullscreen_swipe_back_on")
                                } else {
                                    rememberFeatureString("animation_fullscreen_swipe_back_off")
                                },
                                checked = fullScreenSwipeBackEnabled,
                                enabled = appNavigationSettings.predictiveBackEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setFullScreenSwipeBackEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        AppPreferenceDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            AppText(
                                text = rememberFeatureString("animation_home_motion_title"),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppContentColors.secondaryText()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AppText(
                                text = motionTierLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AppText(
                                text = motionTierHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            AppText(
                                text = rememberFeatureString("animation_home_motion_summary"),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }

            //  界面动效（全 App 入场）
            item(key = "animation_page_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(rememberFeatureString("animation_section_page"))
                }
            }
            item(key = "animation_page") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceGroup {
                        com.android.purebilibili.feature.settings.ScrollFeedbackPreference()
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.ui_entrance_animation_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.UI_ENTRANCE_ANIMATION),
                                title = localizedAnimationSettingTitle("animation.ui_entrance_animation_enabled"),
                                subtitle = rememberFeatureString("animation_ui_entrance_summary"),
                                checked = uiEntranceAnimationEnabled,
                                onCheckedChange = { value ->
                                    scope.launch {
                                        SettingsManager.setUiEntranceAnimationEnabled(context, value)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                        if (foldableUnfoldEffectSupported) {
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.foldable_unfold_effect_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_EFFECT),
                                    title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_enabled"),
                                    subtitle = rememberFeatureString("animation_foldable_unfold_summary"),
                                    checked = foldableUnfoldEffectEnabled,
                                    onCheckedChange = { value ->
                                        scope.launch {
                                            SettingsManager.setFoldableUnfoldEffectEnabled(context, value)
                                        }
                                    },
                                    iconTint = AppContentColors.secondaryText()
                                )
                            }
                            if (foldableUnfoldEffectEnabled) {
                                AppPreferenceDivider()
                                SettingsItemAnchor("animation.foldable_unfold_effect_intensity") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_INTENSITY),
                                        title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_intensity"),
                                        subtitle = when (foldableUnfoldEffectIntensity) {
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.GENTLE ->
                                                rememberFeatureString("animation_foldable_unfold_intensity_gentle_summary")
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD ->
                                                rememberFeatureString("animation_foldable_unfold_intensity_standard_summary")
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.RICH ->
                                                rememberFeatureString("animation_foldable_unfold_intensity_rich_summary")
                                        },
                                        options = listOf(
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.GENTLE,
                                                label = rememberFeatureString("animation_foldable_unfold_intensity_gentle"),
                                                description = rememberFeatureString("animation_foldable_unfold_intensity_gentle_summary"),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD,
                                                label = rememberFeatureString("animation_foldable_unfold_intensity_standard"),
                                                description = rememberFeatureString("animation_foldable_unfold_intensity_standard_summary"),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.RICH,
                                                label = rememberFeatureString("animation_foldable_unfold_intensity_rich"),
                                                description = rememberFeatureString("animation_foldable_unfold_intensity_rich_summary"),
                                            ),
                                        ),
                                        selectedValue = foldableUnfoldEffectIntensity,
                                        onSelectionChange = { intensity ->
                                            scope.launch {
                                                SettingsManager.setFoldableUnfoldEffectIntensity(context, intensity)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                SettingsItemAnchor("animation.foldable_unfold_effect_mode") {
                                    SettingsSingleChoicePreference(
                                        icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_MODE),
                                        title = localizedAnimationSettingTitle("animation.foldable_unfold_effect_mode"),
                                        subtitle = when (foldableUnfoldEffectMode) {
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO ->
                                                rememberFeatureString("animation_foldable_unfold_mode_auto_summary")
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SYMMETRIC ->
                                                rememberFeatureString("animation_foldable_unfold_mode_symmetric_summary")
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_LEFT ->
                                                rememberFeatureString("animation_foldable_unfold_mode_single_left_summary")
                                            com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_RIGHT ->
                                                rememberFeatureString("animation_foldable_unfold_mode_single_right_summary")
                                        },
                                        options = listOf(
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO,
                                                label = rememberFeatureString("animation_foldable_unfold_mode_auto"),
                                                description = rememberFeatureString("animation_foldable_unfold_mode_auto_summary"),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SYMMETRIC,
                                                label = rememberFeatureString("animation_foldable_unfold_mode_symmetric"),
                                                description = rememberFeatureString("animation_foldable_unfold_mode_symmetric_summary"),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_LEFT,
                                                label = rememberFeatureString("animation_foldable_unfold_mode_single_left"),
                                                description = rememberFeatureString("animation_foldable_unfold_mode_single_left_summary"),
                                            ),
                                            AppSegmentOption(
                                                value = com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_RIGHT,
                                                label = rememberFeatureString("animation_foldable_unfold_mode_single_right"),
                                                description = rememberFeatureString("animation_foldable_unfold_mode_single_right_summary"),
                                            ),
                                        ),
                                        selectedValue = foldableUnfoldEffectMode,
                                        onSelectionChange = { mode ->
                                            scope.launch {
                                                SettingsManager.setFoldableUnfoldEffectMode(context, mode)
                                            }
                                        },
                                        iconTint = AppContentColors.secondaryText(),
                                    )
                                }
                                AppPreferenceDivider()
                                FoldableUnfoldLivePreviewCard(
                                    intensity = foldableUnfoldEffectIntensity,
                                    foldMode = foldableUnfoldEffectMode,
                                    onOpenDiagnostics = { showFoldableDiagnosticsSheet = true },
                                )
                            }
                            AppPreferenceDivider()
                            SettingsItemAnchor("animation.foldable_unfold_diagnostics") {
                                AppPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLDABLE_UNFOLD_DIAGNOSTICS),
                                    title = localizedAnimationSettingTitle("animation.foldable_unfold_diagnostics"),
                                    subtitle = rememberFoldableDiagnosticsEntrySubtitle(),
                                    onClick = { showFoldableDiagnosticsSheet = true },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.global_drag_feedback_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.DRAG_FEEDBACK),
                                title = localizedAnimationSettingTitle("animation.global_drag_feedback_enabled"),
                                subtitle = rememberFeatureString("animation_drag_feedback_summary"),
                                checked = globalDragFeedbackEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setGlobalDragFeedbackEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.external_drag_share_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_SHARE),
                                title = settingItemTitle("animation.external_drag_share_enabled"),
                                subtitle = if (externalDragShareEnabled) {
                                    "允许长按分享卡片或用键鼠拖拽内容至中转站、原子岛与分屏窗口"
                                } else {
                                    "关闭后不再从卡片或分享预览发起跨应用系统拖拽"
                                },
                                checked = externalDragShareEnabled,
                                onCheckedChange = { value ->
                                    scope.launch { SettingsManager.setExternalDragShareEnabled(context, value) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.haptic_feedback_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HAPTIC_FEEDBACK),
                                title = localizedAnimationSettingTitle("animation.haptic_feedback_enabled"),
                                subtitle = rememberFeatureString("animation_haptic_summary"),
                                checked = state.hapticFeedbackEnabled,
                                onCheckedChange = viewModel::toggleHapticFeedback,
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (state.hapticFeedbackEnabled) {
                            AppPreferenceDivider()
                            SettingsItemAnchor(HAPTIC_TEXTURE_SETTING_ID) {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HAPTIC_TEXTURE),
                                    title = localizedAnimationSettingTitle(HAPTIC_TEXTURE_SETTING_ID),
                                    subtitle = hapticTexture.description,
                                    options = com.android.purebilibili.core.ui.AppHapticTexture.entries.map { texture ->
                                        AppSegmentOption(
                                            value = texture,
                                            label = texture.label,
                                            description = texture.description,
                                        )
                                    },
                                    selectedValue = hapticTexture,
                                    onSelectionChange = { selected ->
                                        com.android.purebilibili.core.ui.AppActionHaptics.dispatch {
                                            performRichHaptic(
                                                com.android.purebilibili.core.ui.AppRichHapticPattern.ACTION_CONFIRM,
                                                selected,
                                            )
                                        }
                                        scope.launch { SettingsManager.setHapticTexture(context, selected) }
                                    },
                                    iconTint = AppContentColors.secondaryText(),
                                )
                            }
                            AppPreferenceDivider()
                            HapticScenePreference(enabled = true)
                        }
                        // 「点按文字复制」唯一入口位于「界面外观 -> 文字与显示大小」。
                        // 加载占位动画不是玻璃/模糊效果,归入页面动效分组。
                        AppPreferenceDivider()
                        SettingsItemAnchor("animation.skeleton_breathing_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.SKELETON_BREATHING),
                                title = localizedAnimationSettingTitle("animation.skeleton_breathing_enabled"),
                                subtitle = rememberFeatureString("animation_skeleton_summary"),
                                checked = skeletonBreathingEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SkeletonSettingsStore
                                            .setBreathingEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (entranceDowngradedBySystem) {
                            AppPreferenceDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                AppText(
                                    text = rememberFeatureString("animation_reduced_motion_notice"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText()
                                )
                            }
                        }
                    }
                }
            }

            }

            //  提示
            if (!advancedOnly) {
            item {
                Box(modifier = Modifier.entrance()) {
                    AppSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(
                                rememberSettingsVector("ph_lightbulb_24", "ms_lightbulb_24"),
                                contentDescription = null,
                                tint = warningTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            AppText(
                                text = rememberFeatureString("animation_performance_hint"),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                    }
                }
            }

            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    val importSession = pendingLiquidGlassImport
    if (importSession != null) {
        val importCount = remember(importSession) {
            flattenSettingsShareSections(importSession.profile.sections).size
        }
        AppAlertDialog(
            onDismissRequest = {
                if (!isLiquidGlassImporting) pendingLiquidGlassImport = null
            },
            title = {
                AppText(
                    text = rememberFeatureString("animation_import_title"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(
                        text = rememberFeatureString("animation_import_profile", importSession.profile.profileName),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppText(
                        text = rememberFeatureString("animation_import_details", importCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppText(
                        text = rememberFeatureString("animation_import_unchanged"),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.link(),
                    )
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        if (isLiquidGlassImporting) return@AppDialogAction
                        scope.launch {
                            isLiquidGlassImporting = true
                            try {
                                liquidGlassShareService.applyLiquidGlassImport(importSession)
                                    .onSuccess { result ->
                                        pendingLiquidGlassImport = null
                                        PlatformToastBridge.show(
                                            context,
                                            featureString("animation_import_success", result.appliedKeys.size, context = context),
                                        )
                                    }
                                    .onFailure { error ->
                                        PlatformToastBridge.show(
                                            context,
                                            error.message ?: featureString("animation_glass_import_failed", context = context),
                                        )
                                    }
                            } finally {
                                isLiquidGlassImporting = false
                            }
                        }
                    },
                ) {
                    AppText(
                        if (isLiquidGlassImporting) {
                            rememberFeatureString("animation_import_applying")
                        } else {
                            rememberFeatureString("animation_import_confirm")
                        },
                    )
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        if (!isLiquidGlassImporting) pendingLiquidGlassImport = null
                    },
                ) {
                    AppText(rememberFeatureString("common_cancel"))
                }
            },
        )
    }

    if (showFoldableDiagnosticsSheet) {
        FoldableUnfoldDiagnosticsSheet(
            onDismiss = { showFoldableDiagnosticsSheet = false },
        )
    }
}
