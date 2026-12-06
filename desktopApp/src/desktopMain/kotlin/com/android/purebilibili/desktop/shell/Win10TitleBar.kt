package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.desktop.power.DesktopPowerSavingState
import java.awt.MouseInfo
import java.awt.Window

@Composable
fun Win10TitleBar(
    title: String = "BiliPai",
    @Suppress("UNUSED_PARAMETER") canNavigateBack: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onNavigateBack: () -> Unit = {},
    window: Window?,
    windowState: WindowState,
    @Suppress("UNUSED_PARAMETER") powerState: DesktopPowerSavingState = DesktopPowerSavingState(),
    @Suppress("UNUSED_PARAMETER") pipActive: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onTogglePiP: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onMinimizeToTray: () -> Unit = {},
    onMinimizeWindow: () -> Unit,
    onToggleMaximize: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSnapLeft: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onSnapRight: () -> Unit = {},
    onCloseWindow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastClickMs by remember { mutableStateOf(0L) }
    var dragStartWindowX by remember { mutableStateOf(0) }
    var dragStartWindowY by remember { mutableStateOf(0) }
    var dragStartMouseX by remember { mutableStateOf(0) }
    var dragStartMouseY by remember { mutableStateOf(0) }

    val bgColor = AppSurfaceTokens.chromeBackground()
    val dividerColor = AppSurfaceTokens.divider().copy(alpha = 0.5f)
    val primaryTextColor = AppContentColors.primaryText()
    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(bgColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Draggable / Double-click maximize caption area (supports Win32 native Aero Snap + fallback)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(window, windowState) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press && event.buttons.isPrimaryPressed) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastClickMs <= 320L) {
                                        lastClickMs = 0L
                                        onToggleMaximize()
                                    } else {
                                        lastClickMs = now
                                        if (window != null) {
                                            Win10NativeWindowSupport.beginNativeWindowDrag(window)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .then(
                        if (window == null || !Win10NativeWindowSupport.isWindowsHost()) {
                            Modifier.pointerInput(window, windowState) {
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
                                    onDragEnd = {
                                        val pointer = runCatching { MouseInfo.getPointerInfo().location }.getOrNull()
                                            ?: return@detectDragGestures
                                        val usable = java.awt.GraphicsEnvironment
                                            .getLocalGraphicsEnvironment()
                                            .maximumWindowBounds
                                        when (Win10NativeWindowSupport.resolveWindowEdgeSnapTarget(pointer.x, pointer.y, usable)) {
                                            Win10EdgeSnapTarget.LEFT -> onSnapLeft()
                                            Win10EdgeSnapTarget.RIGHT -> onSnapRight()
                                            Win10EdgeSnapTarget.MAXIMIZE -> windowState.placement = WindowPlacement.Maximized
                                            Win10EdgeSnapTarget.NONE -> Unit
                                        }
                                    },
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 12.dp),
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
                    text = title.ifBlank { "BiliPai" },
                    color = primaryTextColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Standard Windows 10 right-aligned 3-button caption controls
            Row(
                modifier = Modifier.fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WindowCaptionControlButton(
                    label = "—",
                    contentDescription = "最小化",
                    onClick = onMinimizeWindow,
                )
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
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            thickness = 0.5.dp,
            color = dividerColor,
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
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val containerColor = when {
        isClose && hovered -> Color(0xFFE81123)
        hovered -> AppContentColors.primaryText().copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val contentColor = when {
        isClose && hovered -> Color.White
        else -> AppContentColors.primaryText()
    }
    Box(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(containerColor)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Normal,
        )
    }
}
