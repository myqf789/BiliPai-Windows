package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.appTextStyleWithLineHeightStyle
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.home.platformNavigationBarsIgnoringVisibility

@Composable
fun IllustratedSkinBottomBar(
    decoration: BottomBarUiSkinDecoration,
    currentItem: BottomNavItem,
    visibleItems: List<BottomNavItem>,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    itemLabels: Map<String, String> = emptyMap(),
    dynamicUnreadCount: Int = 0,
    showIcon: Boolean = true,
    showText: Boolean = true,
    includeNavigationInset: Boolean = true,
) {
    val sampledIllustratedTailLum by rememberSkinRegionLuminance(
        filePath = decoration.bottomTrimImagePath,
        topFraction = 0.35f,
        bottomFraction = 1f,
    )
    val colors = resolveBottomBarSkinContentColors(
        selectedColor = decoration.bottomSelectedTint.takeUnless { it == Color.Unspecified } ?: AppContentColors.accent(),
        unselectedColor = decoration.bottomUnselectedTint.takeUnless { it == Color.Unspecified } ?: AppContentColors.primaryText(),
        skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
            skinTrimTint = decoration.bottomTrimTint,
            sampledTailLuminance = sampledIllustratedTailLum,
        ),
    )
    BoxWithConstraints(modifier = modifier) {
        val preferredIconSize = resolveIllustratedSkinIconSize(maxWidth / visibleItems.size.coerceAtLeast(1))
        val iconSize = if (showText) minOf(preferredIconSize, resolveBottomBarSkinDockIconSize()) else preferredIconSize
        Box(modifier = Modifier.fillMaxWidth()) {
            BottomBarSkinDecorativeTrim(
                decoration = decoration,
                liquidGlassEnabled = false,
                blurEnabled = false,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (includeNavigationInset) {
                            Modifier.windowInsetsPadding(WindowInsets.platformNavigationBarsIgnoringVisibility)
                        } else {
                            Modifier
                        }
                    )
                    .height(resolveBottomBarSkinDockHeight())
                    .selectableGroup(),
            ) {
                visibleItems.forEach { item ->
                    val selected = item == currentItem
                    val label = resolveBottomNavItemLabel(item, itemLabels)
                    val contentColor = if (selected) colors.selectedColor else colors.unselectedColor
                    val iconPath = decoration.illustratedIconPathFor(item, selected, visibleItems)
                    val badge = formatBottomBarDynamicReminderBadge(
                        if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) dynamicUnreadCount else 0
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected = selected, role = Role.Tab, onClick = { onItemClick(item) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (showIcon) {
                            BottomBarReminderBadgeAnchor(
                                badgeText = badge,
                                modifier = Modifier
                                    .align(if (showText) Alignment.TopCenter else Alignment.Center)
                                    .padding(top = if (showText) resolveBottomBarSkinDockIconTopPadding() else 0.dp),
                            ) {
                                if (iconPath != null) {
                                    BottomBarSkinIcon(
                                        iconPath = iconPath,
                                        contentDescription = if (showText) null else label,
                                        selected = selected,
                                        size = iconSize,
                                    )
                                } else {
                                    AppIcon(
                                        imageVector = resolveSharedBottomBarIcon(item, selected, SharedFloatingBottomBarIconStyle.MIUIX),
                                        contentDescription = if (showText) null else label,
                                        tint = contentColor,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }
                        if (showText) {
                            AppText(
                                text = label,
                                color = contentColor,
                                style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle),
                                fontSize = resolveBottomBarSkinDockLabelFontSize(
                                    fontScale = LocalDensity.current.fontScale,
                                    typography = MaterialTheme.typography,
                                ),
                                lineHeight = resolveBottomBarSkinDockLabelLineHeight(LocalDensity.current.fontScale),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(if (showIcon) Alignment.BottomCenter else Alignment.Center)
                                    .padding(bottom = 4.dp)
                                    .bottomBarSkinLabelScrim(colors.labelScrimColor, colors.labelScrimAlpha),
                            )
                        }
                    }
                }
            }
        }
    }
}
