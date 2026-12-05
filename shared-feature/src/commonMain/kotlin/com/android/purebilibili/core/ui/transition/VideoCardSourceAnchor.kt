package com.android.purebilibili.core.ui.transition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import com.android.purebilibili.navigation3.NavigationSharedContainerSource

val LocalVideoCardSourceTrackingEnabled = compositionLocalOf { false }

/**
 * Multiplatform return-landing anchor handle for a clicked video card.
 * On Android it holds a weak reference to the live [VideoCardSourceInstance]; on Desktop it is a no-op anchor.
 */
expect class VideoCardSourceAnchor {
    fun cornerRadiusDp(): Int?
    fun boundsInRoot(allowPartial: Boolean = false): Rect?
    fun hasCoordinates(coordinates: LayoutCoordinates?): Boolean
}

expect object VideoCardSourceInstances {
    fun recordClick(bvid: String, bounds: Rect)
    fun takeAnchor(bvid: String): VideoCardSourceAnchor?
    fun hasClickedAnchor(bvid: String): Boolean
    fun clearClickedAnchor(bvid: String)
}

@Composable
expect fun Modifier.videoCardSourceAnchor(
    bvid: String,
    shape: Shape,
    enabled: Boolean = LocalVideoCardSourceTrackingEnabled.current,
    sharedSource: NavigationSharedContainerSource? = null,
    drawSharedContent: Boolean = true,
    recordSharedSourceLayer: Boolean = true,
    returnHandledByOwner: Boolean = false,
    landingStyle: NavigationReturnLandingStyle = NavigationReturnLandingStyle.CONTROL,
    sourceLayout: VideoCardSourceLayout? = null,
    onPositioned: ((LayoutCoordinates) -> Unit)? = null,
): Modifier
