package com.android.purebilibili.core.ui.effect

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Applies a liquid glass refraction effect to an element with a transparent
 * background, letting the shader sample whatever is rendered below it in the
 * graphics layer stack (Android 13+ AGSL; Desktop uses lightweight Compose/Skia fallback).
 */
expect fun Modifier.liquidGlassBackground(
    refractIntensity: Float = 0.2f,
    scrollOffsetProvider: () -> Float, // Use lambda to avoid recomposition
    backgroundColor: Color = Color.Transparent,
): Modifier

object LiquidGlassBackgroundShader {
    const val SHADER = """
        uniform shader img;

        uniform float2 resolution;
        uniform float refract_intensity;
        uniform float scroll_offset;
        uniform float4 background_color;  // Premultiplied

        half4 main(in float2 fragCoord) {
            half2 uv = fragCoord;
            half2 minUV = half2(0.0);
            half2 maxUV = half2(resolution.x - 1.0, resolution.y - 1.0);

            if (refract_intensity <= 0.001) {
                half4 s = img.eval(uv);
                return s * (1.0 - background_color.a) + background_color;
            }

            // Create vertical wave distortion based on scroll
            float scrollProgress = scroll_offset * 0.008;
            float waveX = sin(fragCoord.x * 0.025 + scrollProgress) * 0.6;
            float waveY = cos(fragCoord.y * 0.015 + scrollProgress * 0.5) * 0.8;
            float wave = waveX * waveY + sin(scrollProgress * 0.3) * 0.4;

            float2 offset = float2(wave * 0.4, wave * 1.2) * (refract_intensity * 50.0);
            uv = clamp(uv + offset, minUV, maxUV);

            float aberration = refract_intensity * 0.35;
            float2 aberrOffset = float2(aberration * 4.0, aberration * 1.5);
            half r = img.eval(clamp(uv + aberrOffset, minUV, maxUV)).r;
            half4 centerSample = img.eval(uv);
            half b = img.eval(clamp(uv - aberrOffset, minUV, maxUV)).b;
            half4 sampled = half4(r, centerSample.g, b, centerSample.a);

            // Blend with semi-transparent background for legibility
            return sampled * (1.0 - background_color.a) + background_color;
        }
    """
}
