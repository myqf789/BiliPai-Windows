package com.android.purebilibili.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope

internal actual class PlatformPressShader actual constructor() {
    actual val isSupported: Boolean = false

    actual fun draw(scope: DrawScope, progress: Float, position: Offset) {
        // Desktop falls back to AppPressHighlight's lightweight pure Compose blendMode Plus highlight.
    }
}
