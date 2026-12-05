package com.android.purebilibili.feature.video.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuScope
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuSource
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import com.android.purebilibili.core.ui.components.appValueChangeWithFeedback
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import kotlin.math.roundToInt

enum class PlayerListPopupPlacement { CENTER, START, END, END_BOTTOM, ANCHOR_END }

/** 同窗玻璃宿主可用时使用统一菜单；关闭玻璃及独立窗口保持原生组件。 */
@Composable
fun PlayerSelectionPopup(
    title: String,
    showTitle: Boolean = true,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    placement: PlayerListPopupPlacement = PlayerListPopupPlacement.CENTER,
    maxHeight: Dp? = 440.dp,
    minWidth: Dp = 120.dp,
    anchorBounds: IntRect? = null,
    scrollState: ScrollState = rememberScrollState(),
    maxWidth: Dp = 288.dp,
    sourceLayer: GraphicsLayer? = null,
    source: AppGlassMenuSource? = LocalAppGlassMenuSource.current,
    onSourceVisibilityChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val glassSource = source
    if (!rememberPlayerPopupHostActive(onDismissRequest)) return
    val anchorToGlassSource = glassSource?.isAvailable == true && appGlassMenuAvailable()
    if (placement == PlayerListPopupPlacement.ANCHOR_END && anchorBounds == null && !anchorToGlassSource) return
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val screenWidthDp = with(density) { windowSize.width.toDp() }.value.roundToInt().coerceAtLeast(1)
    val screenHeightDp = with(density) { windowSize.height.toDp() }.value.roundToInt().coerceAtLeast(1)
    val safe = playerPanelSafeWindowBounds()
    val popupAnchorBounds = anchorBounds?.let { resolvePlayerPopupAnchorBounds(it, safe) }
    val glassPolicy = resolvePlayerSettingsMenuLayoutPolicy(
        screenWidthDp = screenWidthDp,
        screenHeightDp = screenHeightDp,
    )
    val glassMaxWidth = maxWidth.coerceAtMost(glassPolicy.maxWidthDp.dp)
    val glassMaxHeight = maxHeight?.coerceAtMost(glassPolicy.maxHeightDp.dp) ?: glassPolicy.maxHeightDp.dp
    if (AppGlassMenu(
            expanded = true,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            title = title,
            placement = if (anchorToGlassSource) AppGlassMenuPlacement.ANCHOR_END else when (placement) {
                PlayerListPopupPlacement.CENTER -> AppGlassMenuPlacement.CENTER
                PlayerListPopupPlacement.START -> AppGlassMenuPlacement.START
                PlayerListPopupPlacement.END -> AppGlassMenuPlacement.END
                PlayerListPopupPlacement.END_BOTTOM -> AppGlassMenuPlacement.END_BOTTOM
                PlayerListPopupPlacement.ANCHOR_END -> AppGlassMenuPlacement.ANCHOR_END
            },
            anchorBounds = popupAnchorBounds?.takeUnless { anchorToGlassSource }?.let {
                androidx.compose.ui.geometry.Rect(
                    it.left.toFloat(),
                    it.top.toFloat(),
                    it.right.toFloat(),
                    it.bottom.toFloat(),
                )
            },
            minWidth = minWidth.coerceAtMost(glassMaxWidth),
            maxWidth = glassMaxWidth,
            maxHeight = glassMaxHeight,
            scrollState = scrollState,
            showScrollbar = false,
            fitWholeItems = true,
            useAvailableHeight = true,
            source = source,
            sourceLayer = sourceLayer,
            onSourceVisibilityChange = onSourceVisibilityChange,
        ) {
            Column {
                if (showTitle) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                content()
            }
        }
    ) return

    val direction = LocalLayoutDirection.current
    val gap = with(density) { 4.dp.roundToPx() }
    val requestedMaxHeight = with(density) { maxHeight?.roundToPx() }
    val viewport = resolvePlayerPopupViewport(
        safeWindowBounds = safe,
        requestedMaxHeight = requestedMaxHeight,
        horizontalMargin = gap,
        verticalMargin = gap,
        anchorBounds = popupAnchorBounds.takeIf { placement == PlayerListPopupPlacement.ANCHOR_END },
        anchorGap = gap,
    )
    if (viewport.bounds.width <= 0 || viewport.maxHeight <= 0) return
    val width = with(density) { viewport.bounds.width.toDp() }.coerceAtMost(maxWidth)
    val height = with(density) { viewport.maxHeight.toDp() }
    val menuModifier = modifier
        .widthIn(min = minWidth.coerceAtMost(width), max = width)
        .heightIn(max = height)
        .semantics { paneTitle = title }

    if (placement == PlayerListPopupPlacement.CENTER) {
        AppAlertDialog(
            onDismissRequest = onDismissRequest,
            title = if (showTitle) { { Text(title) } } else null,
            text = {
                Column(modifier = menuModifier.verticalScroll(scrollState)) { content() }
            },
        )
    } else if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        val miuixAnchor = popupAnchorBounds ?: when (placement) {
            PlayerListPopupPlacement.CENTER -> IntRect(safe.center, IntSize.Zero)
            PlayerListPopupPlacement.START -> IntRect(safe.left, safe.center.y, safe.left, safe.center.y)
            PlayerListPopupPlacement.END -> IntRect(safe.right, safe.center.y, safe.right, safe.center.y)
            PlayerListPopupPlacement.END_BOTTOM -> IntRect(safe.right, safe.bottom, safe.right, safe.bottom)
            PlayerListPopupPlacement.ANCHOR_END -> return
        }
        var menuVisible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { menuVisible = true }
        val menuDensity = LocalDensity.current
        val menuHeightPx = with(menuDensity) { height.roundToPx() }
        var menuMeasuredSize by remember { mutableStateOf(IntSize.Zero) }
        com.android.purebilibili.core.ui.LocalNavigationBackHandler(
            enabled = true,
            onBackCompleted = onDismissRequest,
        )
        Popup(
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                clippingEnabled = true,
            ),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onDismissRequest() },
                )
                val menuHeightForDirection = menuMeasuredSize.height.takeIf { it > 0 } ?: menuHeightPx
                val aboveSpaceForDirection = miuixAnchor.top - viewport.bounds.top
                val scaleOrigin = if (menuHeightForDirection <= aboveSpaceForDirection) {
                    TransformOrigin(0.5f, 1f)
                } else {
                    TransformOrigin(0.5f, 0f)
                }
                AnimatedVisibility(
                    visible = menuVisible,
                    enter = fadeIn(tween(120)) + scaleIn(
                        animationSpec = tween(160),
                        initialScale = 0.85f,
                        transformOrigin = scaleOrigin,
                    ),
                    exit = fadeOut(tween(90)) + scaleOut(
                        animationSpec = tween(90),
                        targetScale = 0.85f,
                        transformOrigin = scaleOrigin,
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged { menuMeasuredSize = it }
                        .absoluteOffset {
                            val h = if (menuMeasuredSize.height > 0) {
                                menuMeasuredSize.height
                            } else {
                                menuHeightPx
                            }
                            resolvePlayerPopupOffset(
                                viewport = viewport.bounds,
                                popupSize = IntSize(
                                    menuMeasuredSize.width.takeIf { it > 0 }
                                        ?: with(menuDensity) { minWidth.coerceAtMost(width).roundToPx() },
                                    h,
                                ),
                                placement = placement,
                                anchorBounds = miuixAnchor,
                                layoutDirection = direction,
                                anchorGap = gap,
                            )
                        },
                ) {
                    AppSurface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                    ) {
                        Column(
                            Modifier
                                .widthIn(min = minWidth.coerceAtMost(width), max = width)
                                .heightIn(max = height)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            if (showTitle) SmallTitle(text = title)
                            content()
                        }
                    }
                }
            }
        }
    } else {
        val target = popupAnchorBounds ?: when (placement) {
            PlayerListPopupPlacement.START -> IntRect(safe.left, safe.center.y, safe.left, safe.center.y)
            PlayerListPopupPlacement.END -> IntRect(safe.right, safe.center.y, safe.right, safe.center.y)
            PlayerListPopupPlacement.END_BOTTOM -> IntRect(safe.right, safe.bottom, safe.right, safe.bottom)
            PlayerListPopupPlacement.CENTER,
            PlayerListPopupPlacement.ANCHOR_END -> return
        }
        val origin = remember { mutableStateOf(Offset.Zero) }
        com.android.purebilibili.core.ui.LocalNavigationBackHandler(
            enabled = true,
            onBackCompleted = onDismissRequest,
        )
        Popup(
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                clippingEnabled = true,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { origin.value = it.positionInWindow() },
            ) {
                Box(
                    modifier = Modifier
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset {
                            IntOffset(
                                (target.left - origin.value.x).roundToInt(),
                                (target.top - origin.value.y).roundToInt(),
                            )
                        }
                        .size(
                            width = with(density) { target.width.coerceAtLeast(0).toDp() },
                            height = with(density) { target.height.coerceAtLeast(0).toDp() },
                        ),
                ) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = onDismissRequest,
                        modifier = menuModifier,
                        scrollState = scrollState,
                        properties = PopupProperties(
                            focusable = false,
                            dismissOnBackPress = true,
                            dismissOnClickOutside = true,
                        ),
                    ) {
                        if (showTitle) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        content()
                    }
                }
            }
        }
    }
}

/** 选中态、禁用原因和点击行为共享，行的颜色、尺寸和交互由主题原生组件提供。 */
@Composable
fun PlayerSelectionItem(
    text: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    summary: String? = null,
    modifier: Modifier = Modifier,
    index: Int = 0,
    optionCount: Int = 1,
) {
    PlayerNativeDropdownItem(
        item = DropdownItem(text = text, summary = summary),
        optionSize = optionCount,
        isSelected = selected,
        index = index,
        enabled = enabled,
        modifier = modifier,
        onSelectedIndexChange = { onClick() },
    )
}

@Composable
fun PlayerNativeDropdownItem(
    item: DropdownItem,
    optionSize: Int,
    isSelected: Boolean,
    index: Int,
    enabled: Boolean = item.enabled,
    modifier: Modifier = Modifier,
    onSelectedIndexChange: (Int) -> Unit,
) {
    val itemModifier = modifier.semantics(mergeDescendants = true) { selected = isSelected }
    val selectWithFeedback = appValueChangeWithFeedback<Int>(
        onValueChange = onSelectedIndexChange,
    )
    if (LocalAppGlassMenuScope.current != null) {
        AppDropdownMenuItem(
            modifier = itemModifier,
            text = {
                Column {
                    Text(item.text)
                    item.summary?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            },
            enabled = enabled,
            trailingIcon = if (isSelected) { { Icon(Icons.Default.Check, contentDescription = null) } } else null,
            onClick = { selectWithFeedback(index) },
        )
        return
    }
    if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
        Box(modifier = itemModifier) {
            DropdownImpl(
                item = item,
                optionSize = optionSize,
                isSelected = isSelected,
                index = index,
                enabled = enabled,
                onSelectedIndexChange = selectWithFeedback,
            )
        }
    } else {
        DropdownMenuItem(
            modifier = itemModifier,
            text = {
                Column {
                    Text(text = item.text)
                    item.summary?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            enabled = enabled,
            trailingIcon = if (isSelected) {
                { Icon(Icons.Default.Check, contentDescription = null) }
            } else null,
            onClick = { selectWithFeedback(index) },
        )
    }
}

@Composable
fun Modifier.playerPopupSelectedOption(selected: Boolean): Modifier {
    if (!selected) return this
    if (LocalAppGlassMenuScope.current?.fitWholeItems == true) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(requester) { withFrameNanos { }; requester.bringIntoView() }
    return bringIntoViewRequester(requester)
}
