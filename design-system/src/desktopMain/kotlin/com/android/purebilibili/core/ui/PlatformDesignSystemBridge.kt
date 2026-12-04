package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.math.roundToInt

private const val DESKTOP_COMPAT_SDK_INT = 33
internal const val DESKTOP_TAP_TIMEOUT_MS = 100L

internal actual fun defaultPlatformSdkInt(): Int = DESKTOP_COMPAT_SDK_INT

internal actual fun supportsPlatformScaffoldHaze(): Boolean = true

internal actual fun supportsPlatformPopupGlass(): Boolean = true

internal actual fun platformTapTimeoutMillis(): Long = DESKTOP_TAP_TIMEOUT_MS

@Composable
internal actual fun rememberPlatformScreenSizeDp(): Pair<Int, Int> {
    val containerSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density.coerceAtLeast(0.5f)
    val widthDp = (containerSize.width / density).roundToInt().coerceAtLeast(1)
    val heightDp = (containerSize.height / density).roundToInt().coerceAtLeast(1)
    return widthDp to heightDp
}

@Composable
internal actual fun currentPlatformMenuOwnerToken(): Any = LocalWindowInfo.current

@Composable
internal actual fun rememberPlatformDialogNavigationDispatcherOwner(
    windowScoped: Boolean,
): NavigationEventDispatcherOwner? = LocalNavigationEventDispatcherOwner.current

@Composable
internal actual fun rememberPlatformWindowNavigationDispatcherOwner(): NavigationEventDispatcherOwner? =
    LocalNavigationEventDispatcherOwner.current

@Composable
internal actual fun rememberSheetBlurMotionModifier(
    enabled: Boolean,
    radius: Dp,
    trackPosition: Boolean,
): Modifier = Modifier

internal actual fun copyPlatformTextWithFeedback(
    node: CompositionLocalConsumerModifierNode,
    text: String,
) {
    runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(StringSelection(text.trim()), null)
    }
    node.currentValueOf(com.android.purebilibili.core.ui.components.LocalAppBulletinController)?.show(
        message = "已复制到剪贴板",
        durationMs = 2_000L,
    )
}

internal actual fun createPlatformDialogProperties(
    dismissOnBackPress: Boolean,
    dismissOnClickOutside: Boolean,
    usePlatformDefaultWidth: Boolean,
    decorFitsSystemWindows: Boolean?,
    template: DialogProperties?,
): DialogProperties = DialogProperties(
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
)

internal actual fun platformNoFontPaddingTextStyle(): PlatformTextStyle? = null
