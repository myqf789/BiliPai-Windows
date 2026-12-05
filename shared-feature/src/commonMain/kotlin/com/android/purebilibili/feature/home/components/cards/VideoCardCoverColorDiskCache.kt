package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext

private const val COVER_COLOR_CACHE_MAGIC = 0x42504343 // "BPCC"
private const val COVER_COLOR_CACHE_VERSION = 2
private const val COVER_COLOR_HEADER_BYTES = 12
private const val COVER_COLOR_ENTRY_BYTES = 12
private const val FNV1A_64_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325
private const val FNV1A_64_PRIME = 1099511628211L // 0x100000001b3
internal const val COVER_COLOR_DISK_MAX_ENTRIES = 1024

internal fun hashCoverColorKey64(cacheKey: String): Long {
    var hash = FNV1A_64_OFFSET_BASIS
    val bytes = cacheKey.encodeToByteArray()
    for (byte in bytes) {
        hash = hash xor (byte.toLong() and 0xFFL)
        hash *= FNV1A_64_PRIME
    }
    return hash
}

private fun ByteArray.putIntLE(offset: Int, value: Int) {
    this[offset] = (value and 0xFF).toByte()
    this[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    this[offset + 2] = ((value ushr 16) and 0xFF).toByte()
    this[offset + 3] = ((value ushr 24) and 0xFF).toByte()
}

private fun ByteArray.putLongLE(offset: Int, value: Long) {
    for (i in 0 until 8) {
        this[offset + i] = ((value ushr (i * 8)) and 0xFFL).toByte()
    }
}

private fun ByteArray.getIntLE(offset: Int): Int =
    (this[offset].toInt() and 0xFF) or
        ((this[offset + 1].toInt() and 0xFF) shl 8) or
        ((this[offset + 2].toInt() and 0xFF) shl 16) or
        ((this[offset + 3].toInt() and 0xFF) shl 24)

private fun ByteArray.getLongLE(offset: Int): Long {
    var result = 0L
    for (i in 0 until 8) {
        result = result or ((this[offset + i].toLong() and 0xFFL) shl (i * 8))
    }
    return result
}

internal fun encodeCoverColorDiskEntries(entries: Map<Long, Int>): ByteArray {
    val count = entries.size
    val out = ByteArray(COVER_COLOR_HEADER_BYTES + count * COVER_COLOR_ENTRY_BYTES)
    out.putIntLE(0, COVER_COLOR_CACHE_MAGIC)
    out.putIntLE(4, COVER_COLOR_CACHE_VERSION)
    out.putIntLE(8, count)
    var offset = COVER_COLOR_HEADER_BYTES
    entries.forEach { (keyHash, argb) ->
        out.putLongLE(offset, keyHash)
        out.putIntLE(offset + 8, argb)
        offset += COVER_COLOR_ENTRY_BYTES
    }
    return out
}

internal fun decodeCoverColorDiskEntries(
    bytes: ByteArray,
    maxEntries: Int = COVER_COLOR_DISK_MAX_ENTRIES,
): LinkedHashMap<Long, Int> {
    val result = linkedMapOf<Long, Int>()
    if (bytes.size < COVER_COLOR_HEADER_BYTES || maxEntries <= 0) return result
    if (bytes.getIntLE(0) != COVER_COLOR_CACHE_MAGIC) return result
    if (bytes.getIntLE(4) != COVER_COLOR_CACHE_VERSION) return result
    val count = bytes.getIntLE(8)
    if (count < 0 || bytes.size < COVER_COLOR_HEADER_BYTES + count * COVER_COLOR_ENTRY_BYTES) {
        return result
    }
    val toRead = minOf(count, maxEntries)
    var offset = COVER_COLOR_HEADER_BYTES
    repeat(toRead) {
        val keyHash = bytes.getLongLE(offset)
        val argb = bytes.getIntLE(offset + 8)
        result[keyHash] = argb
        offset += COVER_COLOR_ENTRY_BYTES
    }
    return result
}

internal expect object VideoCardCoverColorDiskCache {
    fun get(context: PlatformContext, cacheKey: String): Color?
    fun put(context: PlatformContext, cacheKey: String, color: Color)
}
