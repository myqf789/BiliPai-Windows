package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import kotlin.math.abs

/** Measurements are consumed in layout/draw, never in composition. */
class LargeScreenVideoTransitionGeometry {
    private var root: LayoutCoordinates? = null
    private var player: LayoutCoordinates? = null
    val playerOrigin = mutableStateOf(Offset.Zero)
    var playerBoundsInRoot: Rect? = null
        private set
    var rootSize: Size = Size.Zero
        private set

    fun recordRoot(coordinates: LayoutCoordinates) {
        root = coordinates
        rootSize = Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
        updateOrigin()
    }

    fun recordPlayer(coordinates: LayoutCoordinates) {
        player = coordinates
        updateOrigin()
    }

    private fun updateOrigin() {
        val ancestor = root?.takeIf { it.isAttached } ?: return
        val coordinates = player?.takeIf { it.isAttached } ?: return
        val bounds = ancestor.localBoundingBoxOf(coordinates, clipBounds = false)
        playerBoundsInRoot = bounds
        val next = bounds.topLeft
        val previous = playerOrigin.value
        if (abs(previous.x - next.x) > 0.5f || abs(previous.y - next.y) > 0.5f) {
            playerOrigin.value = next
        }
    }
}
