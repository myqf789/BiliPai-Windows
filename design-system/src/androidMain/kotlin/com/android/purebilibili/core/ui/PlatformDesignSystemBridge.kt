package com.android.purebilibili.core.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.ViewConfiguration as AndroidViewConfiguration
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner

internal actual fun defaultPlatformSdkInt(): Int = Build.VERSION.SDK_INT

internal actual fun supportsPlatformScaffoldHaze(): Boolean =
    shouldAllowScaffoldHazeEffect(Build.VERSION.SDK_INT)

internal actual fun supportsPlatformPopupGlass(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

internal actual fun platformTapTimeoutMillis(): Long =
    AndroidViewConfiguration.getTapTimeout().toLong()

@Composable
internal actual fun rememberPlatformScreenSizeDp(): Pair<Int, Int> {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp to configuration.screenHeightDp
}

@Composable
internal actual fun currentPlatformMenuOwnerToken(): Any = LocalView.current

@Composable
internal actual fun rememberPlatformDialogNavigationDispatcherOwner(
    windowScoped: Boolean,
): NavigationEventDispatcherOwner? {
    val view = LocalView.current
    val localOwner = LocalNavigationEventDispatcherOwner.current
    return if (windowScoped) view.findViewTreeNavigationEventDispatcherOwner() ?: localOwner else localOwner
}

@Composable
internal actual fun rememberPlatformWindowNavigationDispatcherOwner(): NavigationEventDispatcherOwner? =
    LocalView.current.findViewTreeNavigationEventDispatcherOwner()

@Composable
internal actual fun rememberSheetBlurMotionModifier(
    enabled: Boolean,
    radius: Dp,
    trackPosition: Boolean,
): Modifier {
    val view = LocalView.current
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    ModalWindowBlurBehindEffect(
        enabled = enabled,
        radius = radius,
        progress = {
            if (!trackPosition) 1f else {
                val layout = coordinates[0]
                if (layout == null || !layout.isAttached || layout.size.height == 0) 0f
                else {
                    val top = layout.localToWindow(Offset.Zero).y
                    ((view.rootView.height - top) / layout.size.height.toFloat()).coerceIn(0f, 1f)
                }
            }
        },
    )
    return Modifier.onGloballyPositioned { coordinates[0] = it }
}

internal actual fun copyPlatformTextWithFeedback(
    node: CompositionLocalConsumerModifierNode,
    text: String,
) {
    val context = node.currentValueOf(LocalContext)
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("BiliPai 文本", text.trim()))
    val config = node.currentValueOf(LocalAppThemeConfig)
    if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(AppHapticScene.TEXT)) {
        val feedback = node.currentValueOf(LocalHapticFeedback)
        val textFeedback = (feedback as? AppPolicyHapticFeedback)
            ?.forScene(AppHapticScene.TEXT) ?: feedback
        textFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
        val bulletin = node.currentValueOf(com.android.purebilibili.core.ui.components.LocalAppBulletinController)
        if (bulletin != null) {
            bulletin.show(
                message = "已复制到剪贴板",
                durationMs = 2_000L,
            )
        } else {
            Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
        }
    }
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
    securePolicy = template?.securePolicy ?: SecureFlagPolicy.Inherit,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
    decorFitsSystemWindows = decorFitsSystemWindows ?: template?.decorFitsSystemWindows ?: true,
)

internal actual fun platformNoFontPaddingTextStyle(): PlatformTextStyle? =
    PlatformTextStyle(includeFontPadding = false)
