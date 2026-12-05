// SPDX-License-Identifier: GPL-3.0-only
package com.android.purebilibili.navigation3

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation3.runtime.NavBackStack
import com.android.purebilibili.navigation.AppSystemBackAction
import com.android.purebilibili.navigation.DesktopBackDispatchResult
import com.android.purebilibili.navigation.DesktopBackNavigationPolicy
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent as AwtMouseEvent

object DesktopNav3BackDispatcher {
    fun dispatchBack(
        controller: BiliPaiNavBackStackController,
        isOnHomeTab: Boolean = true,
        onReturnToHomeTab: () -> Unit = {},
    ): Pair<BiliPaiNavBackStackController, DesktopBackDispatchResult> {
        val action = DesktopBackNavigationPolicy.resolveBackAction(
            stackSize = controller.backStack.size,
            isOnHomeTab = isOnHomeTab,
        )
        return when (action) {
            AppSystemBackAction.NAVIGATE_UP -> {
                val updated = controller.pop()
                updated to DesktopBackDispatchResult(
                    consumed = true,
                    action = AppSystemBackAction.NAVIGATE_UP,
                    remainingStackSize = updated.backStack.size,
                )
            }
            AppSystemBackAction.RETURN_TO_ROOT_TAB -> {
                onReturnToHomeTab()
                controller to DesktopBackDispatchResult(
                    consumed = true,
                    action = AppSystemBackAction.RETURN_TO_ROOT_TAB,
                    remainingStackSize = controller.backStack.size,
                )
            }
            AppSystemBackAction.FINISH_ACTIVITY -> {
                controller to DesktopBackDispatchResult(
                    consumed = false,
                    action = AppSystemBackAction.FINISH_ACTIVITY,
                    remainingStackSize = controller.backStack.size,
                )
            }
        }
    }

    fun dispatchBack(
        backStack: NavBackStack<BiliPaiNavKey>,
        isOnHomeTab: Boolean = true,
        onReturnToHomeTab: () -> Unit = {},
    ): DesktopBackDispatchResult {
        val action = DesktopBackNavigationPolicy.resolveBackAction(
            stackSize = backStack.size,
            isOnHomeTab = isOnHomeTab,
        )
        return when (action) {
            AppSystemBackAction.NAVIGATE_UP -> {
                val popped = popBiliPaiNavKey(backStack.toList())
                if (popped.size < backStack.size && backStack.isNotEmpty()) {
                    backStack.removeAt(backStack.lastIndex)
                }
                DesktopBackDispatchResult(
                    consumed = true,
                    action = AppSystemBackAction.NAVIGATE_UP,
                    remainingStackSize = backStack.size,
                )
            }
            AppSystemBackAction.RETURN_TO_ROOT_TAB -> {
                onReturnToHomeTab()
                DesktopBackDispatchResult(
                    consumed = true,
                    action = AppSystemBackAction.RETURN_TO_ROOT_TAB,
                    remainingStackSize = backStack.size,
                )
            }
            AppSystemBackAction.FINISH_ACTIVITY -> {
                DesktopBackDispatchResult(
                    consumed = false,
                    action = AppSystemBackAction.FINISH_ACTIVITY,
                    remainingStackSize = backStack.size,
                )
            }
        }
    }
}

@Composable
fun rememberDesktopNav3BackHandler(
    backStack: NavBackStack<BiliPaiNavKey>,
    isOnHomeTab: Boolean = true,
    onReturnToHomeTab: () -> Unit = {},
    onBeforeBack: (() -> Boolean)? = null,
): () -> Boolean {
    val latestOnReturnToHomeTab = rememberUpdatedState(onReturnToHomeTab)
    val latestOnBeforeBack = rememberUpdatedState(onBeforeBack)
    return remember(backStack, isOnHomeTab) {
        {
            if (latestOnBeforeBack.value?.invoke() == true) {
                true
            } else {
                DesktopNav3BackDispatcher.dispatchBack(
                    backStack = backStack,
                    isOnHomeTab = isOnHomeTab,
                    onReturnToHomeTab = { latestOnReturnToHomeTab.value.invoke() },
                ).consumed
            }
        }
    }
}

/**
 * Binds Desktop `Esc` / `Alt+Left` and mouse `XButton1` (`PointerButton.Back` / AWT button 4)
 * to backstack pop across the hosted Compose subtree.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun DesktopNavigationInputHost(
    onBack: () -> Boolean,
    isTextInputActive: Boolean = false,
    hasOverlayActive: Boolean = false,
    enableGlobalAwtXButtonListener: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val latestOnBack = rememberUpdatedState(onBack)
    val latestTextInputActive = rememberUpdatedState(isTextInputActive)
    val latestOverlayActive = rememberUpdatedState(hasOverlayActive)

    if (enableGlobalAwtXButtonListener) {
        DisposableEffect(Unit) {
            val listener = AWTEventListener { event ->
                val mouseEvent = event as? AwtMouseEvent ?: return@AWTEventListener
                if (mouseEvent.id == AwtMouseEvent.MOUSE_RELEASED &&
                    DesktopBackNavigationPolicy.isMouseBackEvent(mouseEvent)
                ) {
                    latestOnBack.value.invoke()
                }
            }
            val toolkit = Toolkit.getDefaultToolkit()
            runCatching {
                toolkit.addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
            }
            onDispose {
                runCatching {
                    toolkit.removeAWTEventListener(listener)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val isEscape = keyEvent.key == Key.Escape &&
                    DesktopBackNavigationPolicy.shouldHandleEscapeKey(
                        isTextInputActive = latestTextInputActive.value,
                        hasOverlayActive = latestOverlayActive.value,
                        ctrlOrAltOrMetaPressed = keyEvent.isCtrlPressed || keyEvent.isAltPressed || keyEvent.isMetaPressed,
                        shiftPressed = keyEvent.isShiftPressed,
                    )
                val isAltLeft = keyEvent.key == Key.DirectionLeft &&
                    keyEvent.isAltPressed &&
                    !keyEvent.isCtrlPressed &&
                    !keyEvent.isMetaPressed &&
                    !keyEvent.isShiftPressed &&
                    !latestTextInputActive.value
                if (isEscape || isAltLeft) {
                    latestOnBack.value.invoke()
                } else {
                    false
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Release) {
                            val awtMouseEvent = event.nativeEvent as? AwtMouseEvent
                            val isXButton1 = event.button == PointerButton.Back ||
                                DesktopBackNavigationPolicy.isMouseBackEvent(awtMouseEvent)
                            if (isXButton1 && latestOnBack.value.invoke()) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            },
    ) {
        content()
    }
}
