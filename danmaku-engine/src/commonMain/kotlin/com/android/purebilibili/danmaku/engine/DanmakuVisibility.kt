package com.android.purebilibili.danmaku.engine

import kotlin.concurrent.Volatile

/** One immutable selection shared by existing and newly created render data. */
internal class DanmakuVisibility {
    @Volatile
    private var hidden = HiddenItems(emptySet(), emptySet())
    private var closed = false
    private val lock = DanmakuLock()

    private class HiddenItems(val ids: Set<Long>, val texts: Set<String>)

    fun setHiddenItems(ids: Set<Long>, texts: Set<String>): Boolean = lock.withLock {
        val previous = hidden
        if (closed || (previous.ids == ids && previous.texts == texts)) return@withLock false
        // Copy only changed sets; never retain the caller's mutable collections.
        hidden = HiddenItems(
            if (previous.ids == ids) previous.ids else ids.toSet(),
            if (previous.texts == texts) previous.texts else texts.toSet()
        )
        true
    }

    fun isVisible(danmakuId: Long, text: String? = null): Boolean {
        val selection = hidden
        if (danmakuId in selection.ids) return false
        return text == null || text !in selection.texts
    }

    fun close() = lock.withLock {
        closed = true
        hidden = HiddenItems(emptySet(), emptySet())
    }
}
