package com.android.purebilibili.core.ui.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopReduceMotionTest {

    @Test
    fun `resolveReduceMotion returns true when Win32 client area animation is disabled`() {
        assertTrue(DesktopReduceMotionSupport.resolveReduceMotion { false })
    }

    @Test
    fun `resolveReduceMotion returns false when Win32 client area animation is enabled`() {
        assertFalse(DesktopReduceMotionSupport.resolveReduceMotion { true })
    }

    @Test
    fun `resolveReduceMotion falls back safely to false when query returns null`() {
        assertFalse(DesktopReduceMotionSupport.resolveReduceMotion { null })
    }

    @Test
    fun `non-Windows OS safely falls back to null query and false reduceMotion`() {
        assertNull(DesktopReduceMotionSupport.queryClientAreaAnimationsEnabled(osName = "Linux"))
        assertFalse(DesktopReduceMotionSupport.readSystemReduceMotion(osName = "Linux"))
    }

    @Test
    fun `readSystemReduceMotion on host returns consistent boolean without throwing`() {
        val queried = DesktopReduceMotionSupport.queryClientAreaAnimationsEnabled()
        val reduceMotion = DesktopReduceMotionSupport.readSystemReduceMotion()
        assertEquals(queried == false, reduceMotion)
    }

    @Test
    fun `monotonicElapsedMs is non-negative and monotonic`() {
        val t1 = monotonicElapsedMs()
        assertTrue(t1 >= 0L, "Expected non-negative monotonic time, got $t1")
        Thread.sleep(15)
        val t2 = monotonicElapsedMs()
        assertTrue(t2 >= t1, "Expected monotonicElapsedMs() to be non-decreasing: $t1 -> $t2")
    }
}
