package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.desktop.power.DesktopPowerSavingState
import java.awt.MouseInfo
import java.awt.Window

@Composable
fun Win10TitleBar(
    title: String,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    window: Window?,
    windowState: WindowState,
    powerState: DesktopPowerSavingState,
    pipActive: Boolean,
    onTogglePiP: () -> Unit,
    onMinimizeToTray: () -> Unit,
    onMinimizeWindow: () -> Unit,
    onToggleMaximize: () -> Unit,
    onSnapLeft: () -> Unit,
    onSnapRight: () -> Unit,
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastClickMs by remember { mutableStateOf(0L) }
    var dragStartWindowX by remember { mutableStateOf(0) }
    var dragStartWindowY by remember { mutableStateOf(0) }
    var dragStartMouseX by remember { mutableStateOf(0) }
    var dragStartMouseY by remember { mutableStateOf(0) }

    val bgColor = AppSurfaceTokens.chromeBackground()
    val borderColor = AppSurfaceTokens.divider()
    val primaryTextColor = AppContentColors.primaryText()
    val secondaryTextColor = AppContentColors.secondaryText()
    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(bgColor)
            .border(width = 0.5.dp, color = borderColor)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (canNavigateBack) {
            TitleBarChipButton(
                label = "返回",
                icon = {
                    Icon(
                        imageVector = rememberAppBackIcon(),
                        contentDescription = "返回",
                        tint = primaryTextColor,
                        modifier = Modifier.size(14.dp),
                    )
                },
                onClick = onNavigateBack,
            )
        }

        // Draggable / Double-click maximize caption area (supports Win32 native Aero Snap + fallback)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .pointerInput(window, windowState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press) {
                                val now = System.currentTimeMillis()
                                if (now - lastClickMs <= 320L) {
                                    lastClickMs = 0L
                                    onToggleMaximize()
                                } else {
                                    lastClickMs = now
                                    if (window != null && Win10NativeWindowSupport.beginNativeWindowDrag(window)) {
                                        // Native Win32 caption drag & Aero Snap took over.
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(window, windowState) {
                    detectDragGestures(
                        onDragStart = {
                            val pointer = runCatching { MouseInfo.getPointerInfo().location }.getOrNull()
                            dragStartMouseX = pointer?.x ?: 0
                            dragStartMouseY = pointer?.y ?: 0
                            dragStartWindowX = windowState.position.x.value.toInt()
                            dragStartWindowY = windowState.position.y.value.toInt()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pointer = runCatching { MouseInfo.getPointerInfo().location }.getOrNull()
                                ?: return@detectDragGestures
                            if (windowState.placement == WindowPlacement.Maximized) {
                                windowState.placement = WindowPlacement.Floating
                            }
                            val dx = pointer.x - dragStartMouseX
                            val dy = pointer.y - dragStartMouseY
                            windowState.position = WindowPosition(
                                (dragStartWindowX + dx).dp,
                                (dragStartWindowY + dy).dp,
                            )
                        },
                    )
                }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accentColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "B",
                    color = onAccentColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = title,
                color = primaryTextColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = powerState.targetComposeFpsLabel,
                color = secondaryTextColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }

        // PiP Toggle
        TitleBarChipButton(
            label = if (pipActive) "恢复主窗" else "置顶小窗",
            highlighted = pipActive,
            highlightColor = accentColor,
            onClick = onTogglePiP,
        )

        // Snap helpers for borderless Win10
        TitleBarChipButton(label = "左分屏", onClick = onSnapLeft)
        TitleBarChipButton(label = "右分屏", onClick = onSnapRight)

        // Minimize to Tray
        TitleBarChipButton(label = "托盘", onClick = onMinimizeToTray)

        Spacer(Modifier.width(4.dp))

        // Standard window controls: Minimize / Maximize-Restore / Close
        WindowCaptionControlButton(label = "—", contentDescription = "最小化", onClick = onMinimizeWindow)
        WindowCaptionControlButton(
            label = if (windowState.placement == WindowPlacement.Maximized) "❐" else "□",
            contentDescription = "最大化/还原",
            onClick = onToggleMaximize,
        )
        WindowCaptionControlButton(
            label = "✕",
            contentDescription = "关闭",
            isClose = true,
            onClick = onCloseWindow,
        )
    }
}

@Composable
private fun TitleBarChipButton(
    label: String,
    highlighted: Boolean = false,
    highlightColor: Color = MaterialTheme.colorScheme.primary,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val strokeColor = if (highlighted) {
        highlightColor
    } else {
        AppSurfaceTokens.divider()
    }
    val contentColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        AppContentColors.primaryText()
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .border(
                width = 0.5.dp,
                color = strokeColor,
                shape = RoundedCornerShape(6.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon?.invoke()
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun WindowCaptionControlButton(
    label: String,
    contentDescription: String,
    isClose: Boolean = false,
    onClick: () -> Unit,
) {
    val containerColor = if (isClose) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        AppSurfaceTokens.cardContainer()
    }
    val contentColor = if (isClose) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        AppContentColors.primaryText()
    }
    Box(
        modifier = Modifier
            .size(width = 32.dp, height = 26.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(containerColor)
            .clickable(onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
