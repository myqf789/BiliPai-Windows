package com.android.purebilibili.core.ui

import com.android.bilipai.brandmotion.resources.Res
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlueSnowMaidAnimationAssetMappingTest {

    @Test
    fun `all MaidAnimation states map to existing Lottie JSON and static WebP Compose resources`() = runBlocking {
        assertEquals(15, MaidAnimation.entries.size)

        val assetFileRegex = Regex(""""p"\s*:\s*"([^"]+\.webp)"""")
        val opRegex = Regex(""""op"\s*:\s*(\d+)""")
        val ipRegex = Regex(""""ip"\s*:\s*(\d+)""")
        val frRegex = Regex(""""fr"\s*:\s*(\d+)""")

        for (animation in MaidAnimation.entries) {
            assertTrue(animation.durationMs > 0L, "${animation.name} durationMs must be positive")
            if (animation == MaidAnimation.CLEANING) {
                assertTrue(animation.loopsWhileVisible)
            } else {
                assertFalse(animation.loopsWhileVisible)
            }

            // Static DrawableResource accessor exists
            val drawableResource = MaidDesktopAssets.staticDrawable(animation)
            assertTrue(drawableResource.toString().isNotBlank())

            // Lottie JSON exists in composeResources/files/ and matches duration & static WebP asset
            val json = MaidDesktopAssets.loadLottieJson(animation)
            assertTrue(json.isNotBlank(), "Missing Lottie JSON for ${animation.name}")

            val assetMatch = assetFileRegex.find(json)
            assertEquals(
                animation.staticImageFileName,
                assetMatch?.groupValues?.get(1),
                "${animation.name} JSON asset filename mismatch"
            )

            val ip = ipRegex.find(json)?.groupValues?.get(1)?.toLong() ?: 0L
            val op = opRegex.find(json)?.groupValues?.get(1)?.toLong() ?: 0L
            val fr = frRegex.find(json)?.groupValues?.get(1)?.toLong() ?: 60L
            assertEquals(
                animation.durationMs,
                ((op - ip) * 1000L) / fr,
                "${animation.name} durationMs mismatch against Lottie timeline"
            )

            // Static WebP bytes exist in composeResources/drawable/ with valid RIFF/WEBP header
            val webpBytes = Res.readBytes("drawable/${animation.staticImageFileName}")
            assertTrue(webpBytes.size > 12, "Empty WebP for ${animation.name}")
            val riff = webpBytes.decodeToString(0, 4)
            val webp = webpBytes.decodeToString(8, 12)
            assertEquals("RIFF", riff, "${animation.name} static asset is not RIFF")
            assertEquals("WEBP", webp, "${animation.name} static asset is not WEBP")
        }
    }
}
