package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.graphics.RenderEffect

expect class BlurRenderEffectCache() {
    fun resolve(blurRadiusPx: Float): RenderEffect?
    fun clear()
}
