// 文件路径: feature/settings/PermissionSettingsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.adaptiveSquircleBackground
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.core.theme.iOSPink  // 存储权限图标色
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.cast.hasRawLocalNetworkAccess
import com.android.purebilibili.feature.cast.localNetworkRuntimePermissions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 *  权限管理页面
 * 显示应用所有权限的用途说明和当前状态
 */
/**
 *  权限管理页面内容
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSettingsScreen(
    onBack: () -> Unit
) {
    val screenTitle = rememberFeatureString("permission_management_title")
    val backLabel = rememberFeatureString("common_back")
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    EntranceGroup {
        SettingsPageScaffold(
            title = screenTitle,
            onBack = onBack,
            backContentDescription = backLabel,
            bottomContentPadding = bottomPadding,
            scrollHost = SettingsPageScrollHost.External,
        ) {
            PermissionSettingsContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSettingsContent(
    modifier: Modifier = Modifier
) {
    val context = LocalPlatformContext.current

    // 权限列表数据
    val glyphs = currentSettingsIconGlyphs()
    val rememberedSecondaryTextColor = AppContentColors.secondaryText()
    val permissions = remember(rememberedSecondaryTextColor, glyphs) {
        val sdkInt = platformSdkInt()
        listOf(
            PermissionInfo(
                nameKey = "permission_network_access",
                permission = "android.permission.INTERNET",
                descriptionKey = "permission_network_access_description",
                iconName = glyphs.selectIconName("ph_wifi_high_24", "ms_wifi_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = true,
                alwaysGranted = true
            ),
            PermissionInfo(
                nameKey = "permission_network_status",
                permission = "android.permission.ACCESS_NETWORK_STATE",
                descriptionKey = "permission_network_status_description",
                iconName = glyphs.selectIconName("ph_chart_bar_24", "ms_bar_chart_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = true,
                alwaysGranted = true
            ),
            PermissionInfo(
                nameKey = "permission_notifications",
                permission = "android.permission.POST_NOTIFICATIONS",
                descriptionKey = "permission_notifications_description",
                iconName = glyphs.selectIconName("ph_bell_24", "ms_notifications_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = false,
                alwaysGranted = sdkInt < 33
            ),
            PermissionInfo(
                nameKey = "permission_background_service",
                permission = "android.permission.FOREGROUND_SERVICE",
                descriptionKey = "permission_background_service_description",
                iconName = glyphs.selectIconName("ph_play_circle_24", "ms_play_circle_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = true,
                alwaysGranted = true
            ),
            PermissionInfo(
                nameKey = "permission_media_playback_service",
                permission = "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
                descriptionKey = "permission_media_playback_service_description",
                iconName = glyphs.selectIconName("ph_file_audio_24", "ms_audio_file_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = true,
                alwaysGranted = true
            ),
            //  DLNA 投屏所需权限
            PermissionInfo(
                nameKey = if (sdkInt >= 37) "permission_local_network_cast" else "permission_local_network_dlna",
                permission = localNetworkRuntimePermissions().firstOrNull()
                    ?: "android.permission.ACCESS_LOCAL_NETWORK",
                descriptionKey = if (sdkInt >= 37) "permission_local_network_cast_description" else "permission_local_network_dlna_description",
                iconName = glyphs.selectIconName("ph_television_simple_24", "ms_tv_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = false,
                alwaysGranted = localNetworkRuntimePermissions().isEmpty(),
                customCheck = { permissionContext -> hasRawLocalNetworkAccess(permissionContext) }
            ),
             // 📁 存储写入（使用 MediaStore/SAF，不申请所有文件访问）
            PermissionInfo(
                nameKey = "permission_save_images_downloads",
                permission = "scoped_storage",
                descriptionKey = "permission_save_images_downloads_description",
                iconName = glyphs.selectIconName("ph_folder_user_24", "ms_folder_shared_24"),
                iconTint = rememberedSecondaryTextColor,
                isNormal = true,
                alwaysGranted = true
            ),

        )
    }

    // 检查权限状态
    var permissionStates by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    fun refreshPermissionStates() {
        permissionStates = permissions.associate { info ->
            info.permission to if (info.alwaysGranted) {
                true
            } else {
                info.customCheck?.invoke(context)
                    ?: checkPlatformPermissionGranted(context, info.permission)
            }
        }
    }
    LaunchedEffect(permissions) { refreshPermissionStates() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, permissions) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermissionStates()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
    ) {
            Spacer(modifier = Modifier.height(LocalSettingsTopContentPadding.current))
            Box(modifier = Modifier.entrance()) {
                AppText(
                    text = rememberFeatureString("permission_settings_intro"),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            Box(modifier = Modifier.entrance()) {
                AppPreferenceSectionTitle(rememberFeatureString("permission_settings_required_section"))
            }
            Box(modifier = Modifier.entrance()) {
                AppPreferenceGroup {
                    permissions.filter { !it.isNormal }.forEachIndexed { index, info ->
                        if (index > 0) AppHorizontalDivider()
                        PermissionItem(
                            info = info,
                            isGranted = permissionStates[info.permission] ?: false,
                            onOpenSettings = { openSystemAppDetailsSettings(context) },
                        )
                    }
                }
            }

            Box(modifier = Modifier.entrance()) {
                AppPreferenceSectionTitle(rememberFeatureString("permission_settings_auto_granted_section"))
            }
            Box(modifier = Modifier.entrance()) {
                AppPreferenceGroup {
                    permissions.filter { it.isNormal }.forEachIndexed { index, info ->
                        if (index > 0) AppHorizontalDivider()
                        PermissionItem(
                            info = info,
                            isGranted = true,
                            onOpenSettings = null,
                        )
                    }
                }
            }

            Box(modifier = Modifier.entrance()) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    AppText(
                        text = rememberFeatureString("permission_settings_footer"),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
}

private data class PermissionInfo(
    val nameKey: String,
    val permission: String,
    val descriptionKey: String,
    val iconName: String,
    val iconTint: Color,
    val isNormal: Boolean,  // 是否是普通权限（自动授予）
    val alwaysGranted: Boolean = false,  // 是否总是被授予
    val customCheck: ((PlatformContext) -> Boolean)? = null // 自定义检查逻辑
)

/**
 * 单个权限项
 */
@Composable
private fun PermissionItem(
    info: PermissionInfo,
    isGranted: Boolean,
    onOpenSettings: (() -> Unit)?
) {
    val permissionIcon = rememberSettingsVector(info.iconName)
    val name = rememberFeatureString(info.nameKey)
    val description = rememberFeatureString(info.descriptionKey)
    val grantedLabel = rememberFeatureString("permission_status_granted")
    val deniedLabel = rememberFeatureString("permission_status_not_granted")
    val visualSpec = rememberAdaptiveListVisualCapabilities().componentSpec
    val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(info.iconTint)
    val iconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
    val grantedTint = AppContentColors.success()
    val deniedTint = AppContentColors.error()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onOpenSettings != null) { onOpenSettings?.invoke() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标
        if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
            SettingsFunctionIcon(
                title = name,
                imageVector = permissionIcon,
            )
        } else Box(
            modifier = Modifier
                .size(visualSpec.iconContainerSizeDp.dp)
                .adaptiveSquircleBackground(
                    color = effectiveIconTint,
                    cornerRadius = visualSpec.iconCornerRadiusDp.dp,
                ),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                permissionIcon,
                contentDescription = null,
                tint = iconContentColor,
                modifier = Modifier.size(visualSpec.iconGlyphSizeDp.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        // 名称和描述
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText()
            )
            Spacer(modifier = Modifier.height(2.dp))
            AppText(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText()
            )
        }

        // 状态指示器
        if (isGranted) {
            AppIcon(
                rememberSettingsVector("ph_check_circle_24", "ms_check_circle_outline_24"),
                contentDescription = grantedLabel,
                tint = grantedTint,
                modifier = Modifier.size(22.dp)
            )
        } else {
            // 未授权时显示红色的 X
            AppIcon(
                rememberSettingsVector("ph_x_circle_24", "ms_cancel_24"),
                contentDescription = deniedLabel,
                tint = deniedTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
