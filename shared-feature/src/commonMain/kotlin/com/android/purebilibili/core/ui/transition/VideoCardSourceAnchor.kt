package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.geometry.Rect

/**
 * Multiplatform return-landing anchor handle for a clicked video card.
 * On Android it holds a weak reference to the live [VideoCardSourceInstance]; on Desktop it is a no-op anchor.
 */
expect class VideoCardSourceAnchor {
    fun cornerRadiusDp(): Int?
    fun boundsInRoot(allowPartial: Boolean = false): Rect?
}
