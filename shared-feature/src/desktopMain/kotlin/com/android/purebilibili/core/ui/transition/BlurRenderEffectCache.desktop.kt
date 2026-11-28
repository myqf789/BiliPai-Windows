package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.roundToInt

actual class BlurRenderEffectCache {
    private val effects = HashMap<Int, RenderEffect>(16)

    actual fun resolve(blurRadiusPx: Float): RenderEffect? {
        if (!blurRadiusPx.isFinite() || blurRadiusPx <= 0.01f) return null
        val key = blurRadiusPx.roundToInt().coerceAtLeast(1)
        return effects.getOrPut(key) {
            val radius = key.toFloat()
            BlurEffect(radius, radius, TileMode.Clamp)
        }
    }

    actual fun clear() {
        effects.clear()
    }
}
