package com.android.purebilibili.feature.video.ambient

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private class AndroidAmbientCapturedSample(
    private val bitmap: Bitmap,
) : AmbientCapturedSample {
    override fun readPixels(pixels: IntArray, width: Int, height: Int) {
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    }

    override fun toRawImageBitmap(): ImageBitmap? =
        bitmap.copy(Bitmap.Config.ARGB_8888, false)?.asImageBitmap()

    override fun createGlowImageBitmap(
        raw: ImageBitmap,
        pixels: IntArray,
        width: Int,
        height: Int,
        crop: AmbientCropBounds,
        analyzer: AmbientFrameAnalyzer,
    ): ImageBitmap {
        val rawCopy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val gpuGlow = if (rawCopy != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            AmbientGpuBlurPolicy.glow(rawCopy, crop)
        } else {
            null
        }
        val glowBitmap = gpuGlow ?: Bitmap.createBitmap(
            analyzer.blur(pixels, width, height, crop),
            width,
            height,
            Bitmap.Config.ARGB_8888,
        )
        return glowBitmap.asImageBitmap()
    }
}

internal class ViewAmbientFrameSource(private val view: View) : AmbientFrameSource {
    private var scratch: Bitmap? = null
    private val location = IntArray(2)

    override fun boundsInWindow(): Rect? {
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return null
        view.getLocationInWindow(location)
        return Rect(
            location[0].toFloat(),
            location[1].toFloat(),
            (location[0] + view.width).toFloat(),
            (location[1] + view.height).toFloat(),
        )
    }

    override suspend fun capture(width: Int, height: Int): AmbientCapturedSample? = withContext(Dispatchers.Main.immediate) {
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return@withContext null
        val destination = scratch?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                scratch?.recycle()
                scratch = it
            }
        val captured = when (view) {
            is TextureView -> if (view.isAvailable) view.getBitmap(destination) else null
            is SurfaceView -> {
                if (!view.holder.surface.isValid) return@withContext null
                withContext(NonCancellable) {
                    suspendCoroutine { continuation ->
                        try {
                            PixelCopy.request(view, destination, { result ->
                                continuation.resume(destination.takeIf { result == PixelCopy.SUCCESS })
                            }, Handler(Looper.getMainLooper()))
                        } catch (_: IllegalArgumentException) {
                            continuation.resume(null)
                        }
                    }
                }
            }
            else -> null
        }
        captured?.let(::AndroidAmbientCapturedSample)
    }

    override fun release() {
        scratch?.recycle()
        scratch = null
    }
}
