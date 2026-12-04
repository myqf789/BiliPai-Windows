package com.android.purebilibili.danmaku.engine

import android.util.Log

actual typealias PlatformTypeface = android.graphics.Typeface
actual typealias PlatformBitmap = android.graphics.Bitmap
actual typealias PlatformPath = android.graphics.Path
actual typealias PlatformPicture = android.graphics.Picture
actual typealias PlatformRectF = android.graphics.RectF
actual typealias PlatformPointF = android.graphics.PointF

actual fun defaultPlatformTypeface(): PlatformTypeface? = android.graphics.Typeface.DEFAULT

internal actual object DanmakuPlatformLog {
    actual fun d(tag: String, message: String) {
        Log.d(tag, message)
    }

    actual fun w(tag: String, message: String, error: Throwable?) {
        if (error != null) Log.w(tag, message, error) else Log.w(tag, message)
    }

    actual fun e(tag: String, message: String, error: Throwable?) {
        if (error != null) Log.e(tag, message, error) else Log.e(tag, message)
    }
}
