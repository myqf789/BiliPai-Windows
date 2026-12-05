package com.android.purebilibili.core.platform

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.PatternSyntaxException

actual fun platformRandomUuid(): String = UUID.randomUUID().toString()

actual fun platformNameUuid(input: String): String =
    UUID.nameUUIDFromBytes(input.toByteArray(Charsets.UTF_8)).toString()

actual class PlatformWeakReference<T : Any> actual constructor(value: T) {
    private val delegate = java.lang.ref.WeakReference(value)
    actual fun get(): T? = delegate.get()
}

actual fun formatEpochMillis(
    epochMillis: Long,
    pattern: String,
    rootLocale: Boolean,
): String {
    val locale = if (rootLocale) Locale.ROOT else Locale.getDefault()
    val formatter = DateTimeFormatter.ofPattern(pattern, locale)
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}

actual fun formatEpochSeconds(
    epochSeconds: Long,
    pattern: String,
    rootLocale: Boolean,
): String = formatEpochMillis(
    epochMillis = epochSeconds * 1000L,
    pattern = pattern,
    rootLocale = rootLocale,
)

private val chatTimeFormatterLock = Any()
private val chatTimeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
private val chatDateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

actual fun formatChatMessageEpochSeconds(epochSeconds: Long): String {
    if (epochSeconds == 0L) return ""
    val now = Calendar.getInstance()
    val msgTime = Calendar.getInstance().apply { timeInMillis = epochSeconds * 1000L }
    val date = Date(epochSeconds * 1000L)

    val sameDay = now.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == msgTime.get(Calendar.DAY_OF_YEAR)
    if (sameDay) {
        return synchronized(chatTimeFormatterLock) { chatTimeFormatter.format(date) }
    }

    val yesterday = now.apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == msgTime.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) {
        return "昨天 ${synchronized(chatTimeFormatterLock) { chatTimeFormatter.format(date) }}"
    }

    return synchronized(chatTimeFormatterLock) { chatDateTimeFormatter.format(date) }
}

actual fun currentLocalMinuteOfDay(): Int {
    val calendar = Calendar.getInstance()
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}

actual fun sleepMillisInterruptibly(
    millis: Long,
    onInterrupted: () -> Unit,
) {
    try {
        Thread.sleep(millis)
    } catch (_: InterruptedException) {
        Thread.currentThread().interrupt()
        onInterrupted()
    }
}

actual fun validateRegexPattern(pattern: String): String? = try {
    Regex(pattern)
    null
} catch (error: PatternSyntaxException) {
    error.description ?: error.message ?: "无效正则表达式"
}

actual class PlatformAtomicInt actual constructor(initial: Int) {
    private val delegate = AtomicInteger(initial)
    actual fun get(): Int = delegate.get()
    actual fun set(value: Int) = delegate.set(value)
    actual fun incrementAndGet(): Int = delegate.incrementAndGet()
    actual fun getAndSet(value: Int): Int = delegate.getAndSet(value)
}

actual fun <T> createConcurrentMutableSet(): MutableSet<T> = ConcurrentHashMap.newKeySet()

actual fun platformClassName(instance: Any): String = instance::class.java.name

actual fun platformIdentityHashCode(instance: Any): Int = System.identityHashCode(instance)
