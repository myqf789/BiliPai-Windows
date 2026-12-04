package com.android.purebilibili.danmaku.engine

import java.util.logging.Level
import java.util.logging.Logger

actual data class PlatformTypeface(
    val familyName: String = "Microsoft YaHei UI",
    val weight: Int = 400,
    val isBold: Boolean = false,
)

actual class PlatformBitmap(
    val width: Int,
    val height: Int,
    val pixels: ByteArray = ByteArray(0),
)

actual data class PlatformPath(
    val svgPathData: String = "",
)

actual data class PlatformPicture(
    val svgDocument: String = "",
)

actual data class PlatformRectF(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

actual data class PlatformPointF(
    val x: Float = 0f,
    val y: Float = 0f,
)

actual fun defaultPlatformTypeface(): PlatformTypeface? = PlatformTypeface()

internal actual object DanmakuPlatformLog {
    private val logger = Logger.getLogger("com.android.purebilibili.danmaku")

    actual fun d(tag: String, message: String) {
        logger.fine("[$tag] $message")
    }

    actual fun w(tag: String, message: String, error: Throwable?) {
        if (error != null) {
            logger.log(Level.WARNING, "[$tag] $message", error)
        } else {
            logger.warning("[$tag] $message")
        }
    }

    actual fun e(tag: String, message: String, error: Throwable?) {
        if (error != null) {
            logger.log(Level.SEVERE, "[$tag] $message", error)
        } else {
            logger.severe("[$tag] $message")
        }
    }
}
