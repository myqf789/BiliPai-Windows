package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventDispatcherOwner

internal expect fun defaultPlatformSdkInt(): Int

internal expect fun supportsPlatformScaffoldHaze(): Boolean

internal expect fun supportsPlatformPopupGlass(): Boolean

internal expect fun platformTapTimeoutMillis(): Long

@Composable
internal expect fun rememberPlatformScreenSizeDp(): Pair<Int, Int>

@Composable
internal expect fun currentPlatformMenuOwnerToken(): Any

@Composable
internal expect fun rememberPlatformDialogNavigationDispatcherOwner(
    windowScoped: Boolean,
): NavigationEventDispatcherOwner?

@Composable
internal expect fun rememberPlatformWindowNavigationDispatcherOwner(): NavigationEventDispatcherOwner?

@Composable
internal expect fun rememberSheetBlurMotionModifier(
    enabled: Boolean,
    radius: Dp = 24.dp,
    trackPosition: Boolean = true,
): Modifier

internal expect fun copyPlatformTextWithFeedback(
    node: CompositionLocalConsumerModifierNode,
    text: String,
)

internal expect fun createPlatformDialogProperties(
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    usePlatformDefaultWidth: Boolean = true,
    decorFitsSystemWindows: Boolean? = null,
    template: DialogProperties? = null,
): DialogProperties

internal expect fun platformNoFontPaddingTextStyle(): PlatformTextStyle?
