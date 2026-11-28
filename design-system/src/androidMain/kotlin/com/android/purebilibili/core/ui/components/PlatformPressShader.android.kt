package com.android.purebilibili.core.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

internal actual class PlatformPressShader actual constructor() {
    private val delegate = if (Build.VERSION.SDK_INT >= 33) AndroidPressShader() else null

    actual val isSupported: Boolean
        get() = delegate != null

    actual fun draw(scope: DrawScope, progress: Float, position: Offset) {
        if (Build.VERSION.SDK_INT >= 33) {
            delegate?.draw(scope, progress, position)
        }
    }
}

@RequiresApi(33)
private class AndroidPressShader {
    private val shader = RuntimeShader("""
        layout(color) uniform half4 color;
        uniform float radius;
        uniform float2 position;
        half4 main(float2 coord) {
            float dist = distance(coord, position);
            return color * smoothstep(radius, radius * 0.5, dist);
        }
    """.trimIndent())
    private val brush = ShaderBrush(shader)

    fun draw(scope: DrawScope, progress: Float, position: Offset) = with(scope) {
        shader.setColorUniform("color", android.graphics.Color.argb(0.15f * progress, 1f, 1f, 1f))
        shader.setFloatUniform("radius", size.minDimension * 1.5f)
        shader.setFloatUniform("position", position.x.coerceIn(0f, size.width), position.y.coerceIn(0f, size.height))
        drawRect(brush, blendMode = BlendMode.Plus)
    }
}
