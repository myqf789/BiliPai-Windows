package com.android.purebilibili.feature.audio.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIconButtonDefaults
import com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop

@Composable
fun resolveMusicGlassContainerColor(
    glassTintColor: Color,
    isDark: Boolean,
): Color {
    val materialColor = LocalMusicPlayerMaterial.current.surfaceColor
    if (materialColor != Color.Unspecified) return materialColor
    val base = glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface }
    val tonalTarget = if (isDark) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    return lerp(base, tonalTarget, if (isDark) 0.24f else 0.40f)
        .copy(alpha = if (isDark) 0.28f else 0.42f)
}

@Composable
fun resolveMusicGlassBorderColor(
    glassTintColor: Color,
    isDark: Boolean,
): Color {
    val materialColor = LocalMusicPlayerMaterial.current.borderColor
    if (materialColor != Color.Unspecified) return materialColor
    val base = glassTintColor.takeOrElse { MaterialTheme.colorScheme.surface }
    val edge = if (isDark) AppContentColors.primaryText() else MaterialTheme.colorScheme.outline
    return lerp(base, edge, if (isDark) 0.42f else 0.28f)
        .copy(alpha = if (isDark) 0.30f else 0.22f)
}

@Composable
fun MusicBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glassEnabled: Boolean = false,
    miuixBackdrop: MiuixBackdrop? = null,
    liquidGlassTuning: LiquidGlassTuning = resolveLiquidGlassTuning(progress = 0.5f),
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    iconTint: Color = Color.Unspecified,
) {
    GlassIconButton(
        icon = rememberAppBackIcon(),
        description = "返回",
        glassEnabled = glassEnabled,
        miuixBackdrop = miuixBackdrop,
        liquidGlassTuning = liquidGlassTuning,
        glassTintColor = glassTintColor,
        isDarkEnvironment = isDarkEnvironment,
        iconTint = iconTint,
        modifier = modifier,
        onClick = onClick,
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    glassTintColor: Color = Color.Unspecified,
    isDarkEnvironment: Boolean = true,
    iconTint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val elasticState = rememberAppElasticPressState(visualSize = 48.dp)
    val useLiquidGlass = glassEnabled && miuixBackdrop != null
    val resolvedIconTint = if (iconTint != Color.Unspecified) iconTint else MusicContentColor
    // This control owns its backdrop and press transform; native chrome must stay transparent.
    CompositionLocalProvider(
        LocalAppTopBarIconDecorationEnabled provides false,
    ) {
        AppIconButton(
            onClick = onClick,
            colors = AppIconButtonDefaults.colors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
            ),
            modifier = modifier
                .size(48.dp)
                .appElasticPress(state = elasticState, transformInBackdrop = useLiquidGlass)
                .biliPaiFloatingDockShell(
                    backdrop = miuixBackdrop,
                    interactionLayerBlock = elasticState.layerBlock.takeIf { useLiquidGlass },
                    interactionState = elasticState.takeIf { useLiquidGlass },
                    containerColor = if (useLiquidGlass) {
                        resolveBiliPaiBottomBarContainerColor(
                            darkTheme = isDarkEnvironment,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                    } else resolveMusicGlassContainerColor(glassTintColor, isDarkEnvironment),
                    pressProgress = 0f,
                    shape = CircleShape,
                    enabled = glassEnabled,
                    blurEnabled = !glassEnabled,
                    liquidGlassTuning = liquidGlassTuning,
                )
                .then(
                    if (useLiquidGlass) {
                        Modifier
                    } else {
                        Modifier.border(
                            width = 0.5.dp,
                            color = resolveMusicGlassBorderColor(glassTintColor, isDarkEnvironment),
                            shape = CircleShape,
                        )
                    },
                ),
        ) {
            AppIcon(
                icon,
                contentDescription = description,
                tint = resolvedIconTint,
            )
        }
    }
}
