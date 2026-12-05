package com.android.purebilibili.core.ui.transition

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import com.android.purebilibili.navigation3.NavigationSharedContainerSource

actual class VideoCardSourceAnchor {
    actual fun cornerRadiusDp(): Int? = null
    actual fun boundsInRoot(allowPartial: Boolean): Rect? = null
    actual fun hasCoordinates(coordinates: LayoutCoordinates?): Boolean = false
}

actual object VideoCardSourceInstances {
    actual fun recordClick(bvid: String, bounds: Rect) = Unit
    actual fun takeAnchor(bvid: String): VideoCardSourceAnchor? = null
    actual fun hasClickedAnchor(bvid: String): Boolean = false
    actual fun clearClickedAnchor(bvid: String) = Unit
}

@Composable
actual fun Modifier.videoCardSourceAnchor(
    bvid: String,
    shape: Shape,
    enabled: Boolean,
    sharedSource: NavigationSharedContainerSource?,
    drawSharedContent: Boolean,
    recordSharedSourceLayer: Boolean,
    returnHandledByOwner: Boolean,
    landingStyle: NavigationReturnLandingStyle,
    sourceLayout: VideoCardSourceLayout?,
    onPositioned: ((LayoutCoordinates) -> Unit)?,
): Modifier = if (onPositioned == null) this else onPlaced(onPositioned)
