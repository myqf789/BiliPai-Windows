package com.android.purebilibili.feature.profile

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.feature.dynamic.components.isImagePreviewSourceHidden
import com.android.purebilibili.feature.dynamic.components.resolveImagePreviewPlaceholderCacheKey
import com.android.purebilibili.feature.home.UserState
import kotlin.math.roundToInt

@Composable
internal actual fun ProfileAvatarEffect(
    user: UserState,
    expandedFractionProvider: () -> Float,
    statusBarTopPadding: Dp,
    borderColor: Color,
    listState: LazyListState,
    flingBehavior: FlingBehavior,
    onAvatarClick: () -> Unit,
    avatarSourceRect: MutableState<Rect?>,
    avatarEntranceScale: () -> Float,
    modifier: Modifier,
    photoScrollConnection: NestedScrollConnection?,
) {
    val context = LocalPlatformContext.current
    BoxWithConstraints(modifier = modifier) {
        val expanded = expandedFractionProvider().coerceIn(0f, 1f)
        val entranceScale = avatarEntranceScale()
        val avatarSize = (80f + 20f * expanded).dp
        var latestBounds: Rect? = null
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(user.face)
                .memoryCacheKey(resolveImagePreviewPlaceholderCacheKey(user.face) ?: user.face)
                .buildForProfileFusion(),
            contentDescription = "${user.name}的头像，查看大图",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(avatarSize)
                .offset {
                    val x = ((maxWidth.toPx() - avatarSize.toPx()) / 2f).roundToInt()
                    val y = (statusBarTopPadding.toPx() + 8.dp.toPx() * expanded).roundToInt()
                    IntOffset(x, y)
                }
                .graphicsLayer {
                    scaleX = entranceScale
                    scaleY = entranceScale
                    alpha = expanded
                }
                .alpha(if (isImagePreviewSourceHidden(avatarSourceRect.value)) 0f else 1f)
                .clip(CircleShape)
                .border(2.dp, borderColor, CircleShape)
                .onGloballyPositioned { coords -> latestBounds = coords.boundsInWindow() }
                .clickable(enabled = expanded > 0.1f) {
                    avatarSourceRect.value = latestBounds
                    onAvatarClick()
                },
        )
    }
}
