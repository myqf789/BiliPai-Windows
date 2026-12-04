package com.android.purebilibili.danmaku.engine

expect class PlatformTypeface
expect class PlatformBitmap
expect class PlatformPath
expect class PlatformPicture
expect class PlatformRectF
expect class PlatformPointF

expect interface PlatformLongSupplier {
    fun getAsLong(): Long
}

expect fun defaultPlatformTypeface(): PlatformTypeface?

internal expect object DanmakuPlatformLog {
    fun d(tag: String, message: String)
    fun w(tag: String, message: String, error: Throwable? = null)
    fun e(tag: String, message: String, error: Throwable? = null)
}

internal expect class DanmakuLock() {
    fun <T> withLock(block: () -> T): T
}

internal expect fun randomUuidString(): String

internal expect fun parseDanmakuXmlStream(
    rawData: ByteArray,
    onElement: (pAttr: String, content: String) -> Unit,
)

/** Skip sorting an already ordered frame; equal keys preserve their collection order. */
internal fun <T> sortOnlyIfOutOfOrder(items: MutableList<T>, comparator: Comparator<in T>) {
    val iterator = items.iterator()
    if (!iterator.hasNext()) return
    var previous = iterator.next()
    while (iterator.hasNext()) {
        val current = iterator.next()
        if (comparator.compare(previous, current) > 0) {
            items.sortWith(comparator)
            return
        }
        previous = current
    }
}
