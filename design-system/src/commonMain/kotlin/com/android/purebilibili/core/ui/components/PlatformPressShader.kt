package com.android.purebilibili.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope

internal expect class PlatformPressShader() {
    val isSupported: Boolean
    fun draw(scope: DrawScope, progress: Float, position: Offset)
}
