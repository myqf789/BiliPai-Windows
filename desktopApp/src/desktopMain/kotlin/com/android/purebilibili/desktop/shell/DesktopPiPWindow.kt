package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.player.Win32MpvVideoCanvas
import java.awt.Dimension
import java.awt.MouseInfo

@Composable
fun DesktopPiPWindow(
    controller: DesktopPlayerSessionController,
    onRestoreToMainWindow: () -> Unit,
    onClosePiP: () -> Unit,
) {
    val uiState by controller.uiState.collectAsState()
    val windowState = rememberWindowState(width = 420.dp, height = 268.dp)
    var dragStartWindowX by remember { mutableStateOf(0) }
    var dragStartWindowY by remember { mutableStateOf(0) }
    var dragStartMouseX by remember { mutableStateOf(0) }
    var dragStartMouseY by remember { mutableStateOf(0) }

    Window(
        onCloseRequest = onClosePiP,
        state = windowState,
        title = "BiliPai 画中画",
        undecorated = true,
        resizable = true,
        alwaysOnTop = true,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                onRestoreToMainWindow()
                true
            } else {
                false
            }
        },
    ) {
        LaunchedEffect(window) {
            window.minimumSize = Dimension(280, 180)
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, Color(0xFF3A4152), RoundedCornerShape(8.dp)),
            color = Color(0xFF0E1014),
            shape = RoundedCornerShape(8.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Lightweight draggable top bar (kept outside HWND surface so Z-order is never occluded).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(Color(0xFF171B24))
                        .pointerInput(windowState) {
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
                                    windowState.position = WindowPosition(
                                        (dragStartWindowX + (pointer.x - dragStartMouseX)).dp,
                                        (dragStartWindowY + (pointer.y - dragStartMouseY)).dp,
                                    )
                                },
                            )
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = uiState.title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    PiPActionChip(
                        label = if (uiState.engineState.playing) "暂停" else "播放",
                        onClick = { controller.togglePlayPause() },
                    )
                    PiPActionChip(label = "还原", onClick = onRestoreToMainWindow)
                    PiPActionChip(label = "✕", onClick = onClosePiP)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (uiState.listenMode) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("听视频模式中 (vid=no, vo=null)", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            PiPActionChip(label = "恢复视频", onClick = { controller.setListenMode(false) })
                        }
                    } else {
                        Win32MpvVideoCanvas(
                            controller = controller,
                            onHoveredDanmakuChanged = {},
                            onFullscreenRequested = onRestoreToMainWindow,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(Color(0xFF141820))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "置顶小窗 (libmpv HWND)",
                        color = Color(0xFF9AA4B2),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(Modifier.weight(1f))
                    PiPActionChip(label = "-5s", onClick = { controller.seekRelative(-5_000L) })
                    PiPActionChip(label = "+5s", onClick = { controller.seekRelative(5_000L) })
                }
            }
        }
    }
}

@Composable
private fun PiPActionChip(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF282F3D))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
