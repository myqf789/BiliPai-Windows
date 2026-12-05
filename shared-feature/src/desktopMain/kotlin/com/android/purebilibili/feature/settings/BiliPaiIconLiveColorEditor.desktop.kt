package com.android.purebilibili.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.BiliPaiIconColorSettings
import com.android.purebilibili.core.store.automaticBiliPaiIconBackground
import com.android.purebilibili.core.store.biliPaiThemeIconBackground
import com.android.purebilibili.core.store.biliPaiThemeIconColor
import com.android.purebilibili.core.store.getBiliPaiIconColorSettings
import com.android.purebilibili.core.store.getBiliPaiIconColorSettingsSync
import com.android.purebilibili.core.store.isBiliPaiThemeIconExactMatch
import com.android.purebilibili.core.store.resolveBiliPaiThemeIconIndex
import com.android.purebilibili.core.theme.LocalAppThemeIconPrimary
import com.android.purebilibili.core.theme.formatMd3CustomColorHex
import com.android.purebilibili.core.theme.parseMd3CustomColorHex
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText

@Composable
actual internal fun BiliPaiIconLiveColorEditor(
    onApply: (colors: BiliPaiIconColorSettings, appPrimaryColor: Int) -> Unit,
    modifier: Modifier,
) {
    SettingsPlatformHostBridge.biliPaiIconLiveColorEditor?.let { custom ->
        custom()
        return
    }
    val context = LocalPlatformContext.current
    val primary = LocalAppThemeIconPrimary.current.toArgb()
    val flow = remember(context) { getBiliPaiIconColorSettings(context) }
    val saved by flow.collectAsStateWithLifecycle(
        initialValue = remember(context) { getBiliPaiIconColorSettingsSync(context) }
    )
    var editing by rememberSaveable { mutableStateOf(false) }
    val requested = saved.foreground ?: primary
    val matchedIndex = resolveBiliPaiThemeIconIndex(requested, saved.background)
    val matched = biliPaiThemeIconColor(matchedIndex)
    val matchedBg = biliPaiThemeIconBackground(matchedIndex)
    val exactMatch = isBiliPaiThemeIconExactMatch(requested, saved.background, matchedIndex)

    Column(
        modifier = modifier
            .clip(AppShapes.container(ContainerLevel.Card))
            .background(AppSurfaceTokens.cardContainer())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesktopIconBadgePreview(
                argb = matched,
                background = matchedBg,
                description = rememberFeatureString("icon_live_color_matched"),
                modifier = Modifier.size(68.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppText(
                        text = rememberFeatureString("icon_live_color_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconMatchStatusBadge(exact = exactMatch)
                }
                AppText(
                    text = rememberFeatureString(
                        if (saved.foreground == null) "icon_live_color_follow_app"
                        else "icon_live_color_independent"
                    ) + " · " + formatMd3CustomColorHex(Color(matched)),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AppPrimaryButton(
            text = rememberFeatureString("icon_live_color_edit"),
            onClick = { editing = true },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (editing) {
        val initial = saved.foreground ?: primary
        val initialHsv = remember(initial) { argbToHsv(initial) }
        var hue by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[0]) }
        var saturation by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[1]) }
        var brightness by rememberSaveable(initial) { mutableFloatStateOf(initialHsv[2]) }
        var pendingHex by rememberSaveable(initial) { mutableStateOf(formatMd3CustomColorHex(Color(initial))) }
        val draftArgb = Color.hsv(hue, saturation, brightness).toArgb()
        AppAlertDialog(
            onDismissRequest = { editing = false },
            title = { AppText(rememberFeatureString("icon_live_color_edit")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DesktopIconBadgePreview(
                        argb = draftArgb,
                        background = saved.background ?: automaticBiliPaiIconBackground(draftArgb),
                        description = rememberFeatureString("icon_live_color_requested"),
                        modifier = Modifier.size(64.dp).align(Alignment.CenterHorizontally),
                    )
                    ThemeColorSelectionControls(
                        hue = hue,
                        saturation = saturation,
                        brightness = brightness,
                        pendingHex = pendingHex,
                        onHsvChange = { h, s, v ->
                            hue = h; saturation = s; brightness = v
                            pendingHex = formatMd3CustomColorHex(Color.hsv(h, s, v))
                        },
                        onHexChange = { hex ->
                            pendingHex = hex.trim().uppercase().take(7)
                            if (isValidMd3CustomColorHex(pendingHex)) {
                                val hsv = argbToHsv(parseMd3CustomColorHex(pendingHex).toArgb())
                                hue = hsv[0]; saturation = hsv[1]; brightness = hsv[2]
                            }
                        },
                    )
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { editing = false }) { AppText(rememberFeatureString("common_cancel")) }
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    onApply(BiliPaiIconColorSettings(draftArgb, saved.background), primary)
                    PlatformToastBridge.show(context, featureString("icon_live_color_applied_toast", context = context))
                    editing = false
                }) { AppText(rememberFeatureString("icon_live_color_apply")) }
            },
        )
    }
}

@Composable
private fun DesktopIconBadgePreview(
    argb: Int,
    background: Int?,
    description: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(background ?: automaticBiliPaiIconBackground(argb))
    val fgColor = Color(argb)
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .semantics { contentDescription = description },
    ) {
        drawRoundRect(color = bgColor, cornerRadius = CornerRadius(size.minDimension * 0.25f))
        drawCircle(color = fgColor, radius = size.minDimension * 0.28f, center = Offset(size.width / 2f, size.height / 2f))
    }
}
