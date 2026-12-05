package com.android.purebilibili.feature.audio.lyrics.halcyon

import android.graphics.Bitmap
import com.android.purebilibili.feature.common.RasterPixelBuffer

private fun Bitmap.toRasterPixelBuffer(): RasterPixelBuffer? {
    if (width <= 0 || height <= 0 || isRecycled) return null
    val source = if (config == Bitmap.Config.HARDWARE) {
        copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        this
    }
    return try {
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        RasterPixelBuffer(width = source.width, height = source.height, argbPixels = pixels)
    } finally {
        if (source !== this) source.recycle()
    }
}

fun PlayerPalette.Companion.from(bitmap: Bitmap?, light: Boolean = false): PlayerPalette =
    from(bitmap?.toRasterPixelBuffer(), light)

fun PlayerPalette.Companion.pairFrom(bitmap: Bitmap?, light: Boolean = false): Pair<PlayerPalette, PlayerPalette> =
    pairFrom(bitmap?.toRasterPixelBuffer(), light)

fun PlayerPalette.Companion.fromCoverBackground(bitmap: Bitmap?, light: Boolean = false): PlayerPalette =
    fromCoverBackground(bitmap?.toRasterPixelBuffer(), light)

fun PlayerPalette.Companion.fromLyricBackground(bitmap: Bitmap?, light: Boolean = false): PlayerPalette =
    fromLyricBackground(bitmap?.toRasterPixelBuffer(), light)
