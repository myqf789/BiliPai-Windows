package com.android.purebilibili.core.ui.effect

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
actual fun Modifier.liquidGlassBackground(
    refractIntensity: Float,
    scrollOffsetProvider: () -> Float,
    backgroundColor: Color,
): Modifier = composed {
    val shader = remember { RuntimeShader(LiquidGlassBackgroundShader.SHADER) }
    // Cache the RenderEffect once: it references the shader, so updating uniforms below
    // re-renders with new values without allocating a new RenderEffect every frame.
    val liquidGlassRenderEffect = remember(shader) {
        RenderEffect.createRuntimeShaderEffect(shader, "img").asComposeRenderEffect()
    }

    val uniforms = remember(shader) { LiquidGlassUniformCache(shader) }
    val backgroundArgb = remember(backgroundColor) { backgroundColor.toArgb() }
    this.graphicsLayer {
        if (size.width <= 0f || size.height <= 0f) {
            renderEffect = null
        } else {
            uniforms.updateStatic(size.width, size.height, refractIntensity, backgroundArgb)
            // The zero-refraction shader path does not use scrolling. Avoid subscribing to it.
            if (refractIntensity > 0.001f) {
                uniforms.updateScroll(scrollOffsetProvider())
            }
            renderEffect = liquidGlassRenderEffect
        }
    }
}

/** UI-thread cache only; uniform updates must not write Compose Snapshot state. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidGlassUniformCache(private val shader: RuntimeShader) {
    private var width = Float.NaN
    private var height = Float.NaN
    private var intensity = Float.NaN
    private var backgroundArgb: Int? = null
    private var scroll = Float.NaN

    fun updateStatic(nextWidth: Float, nextHeight: Float, nextIntensity: Float, nextBackground: Int) {
        if (width != nextWidth || height != nextHeight) {
            shader.setFloatUniform("resolution", nextWidth, nextHeight)
            width = nextWidth
            height = nextHeight
        }
        if (intensity != nextIntensity) {
            shader.setFloatUniform("refract_intensity", nextIntensity)
            intensity = nextIntensity
        }
        if (backgroundArgb != nextBackground) {
            val alpha = android.graphics.Color.alpha(nextBackground) / 255f
            shader.setFloatUniform(
                "background_color",
                android.graphics.Color.red(nextBackground) / 255f * alpha,
                android.graphics.Color.green(nextBackground) / 255f * alpha,
                android.graphics.Color.blue(nextBackground) / 255f * alpha,
                alpha,
            )
            backgroundArgb = nextBackground
        }
    }

    fun updateScroll(nextScroll: Float) {
        if (scroll != nextScroll) {
            shader.setFloatUniform("scroll_offset", nextScroll)
            scroll = nextScroll
        }
    }
}
