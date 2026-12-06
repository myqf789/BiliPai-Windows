package com.android.purebilibili.feature.home

import com.android.purebilibili.data.model.response.RecommendResponse
import com.android.purebilibili.data.repository.HomeFeedSource
import com.android.purebilibili.data.repository.resolveSingleSourceFallbackNotice
import com.android.purebilibili.data.repository.resolveSingleSourceFallbackOrder
import com.android.purebilibili.data.repository.shouldRetryWbiFeedAfterRefresh
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopLoginHomeFeedFallbackTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `shouldCommitHomeFeedMerge does not swallow post-login empty feed into infinite skeleton`() {
        // After login reset, category videos are empty (mergedCount == 0).
        // Even with incremental refresh enabled, empty incoming + empty merged must trigger error/empty state rather than staying error=null.
        assertFalse(
            shouldCommitHomeFeedMerge(
                incomingCount = 0,
                mergedCount = 0,
                useIncrementalRecommendRefresh = true,
                preserveLoadedPages = false,
            )
        )

        // When previous videos remain on screen during incremental refresh, keep them even if incomingCount == 0.
        assertTrue(
            shouldCommitHomeFeedMerge(
                incomingCount = 0,
                mergedCount = 12,
                useIncrementalRecommendRefresh = true,
                preserveLoadedPages = false,
            )
        )

        // Any non-empty incoming batch commits normally.
        assertTrue(
            shouldCommitHomeFeedMerge(
                incomingCount = 8,
                mergedCount = 8,
                useIncrementalRecommendRefresh = true,
                preserveLoadedPages = false,
            )
        )
    }

    @Test
    fun `shouldRetryWbiFeedAfterRefresh retries once on risk error or empty logged-in result`() {
        assertTrue(shouldRetryWbiFeedAfterRefresh(code = -352, itemCount = 0, attempt = 0))
        assertTrue(shouldRetryWbiFeedAfterRefresh(code = -412, itemCount = 0, attempt = 0))
        assertTrue(shouldRetryWbiFeedAfterRefresh(code = -101, itemCount = 0, attempt = 0))
        assertTrue(shouldRetryWbiFeedAfterRefresh(code = 0, itemCount = 0, attempt = 0))

        assertFalse(shouldRetryWbiFeedAfterRefresh(code = 0, itemCount = 12, attempt = 0))
        assertFalse(shouldRetryWbiFeedAfterRefresh(code = -352, itemCount = 0, attempt = 1))
        assertFalse(shouldRetryWbiFeedAfterRefresh(code = 0, itemCount = 0, attempt = 1))
    }

    @Test
    fun `single-source fallback order prioritizes personalized mobile feed when access token exists`() {
        assertEquals(
            listOf(HomeFeedSource.MOBILE, HomeFeedSource.DESKTOP),
            resolveSingleSourceFallbackOrder(HomeFeedSource.WEB, hasAccessToken = true),
        )
        assertEquals(
            listOf(HomeFeedSource.DESKTOP, HomeFeedSource.MOBILE),
            resolveSingleSourceFallbackOrder(HomeFeedSource.WEB, hasAccessToken = false),
        )
        assertEquals(
            "手机端推荐不可用，已使用网页端推荐",
            resolveSingleSourceFallbackNotice(HomeFeedSource.MOBILE, HomeFeedSource.WEB),
        )
        assertEquals(
            "网页端推荐暂不可用，已切换移动端推荐",
            resolveSingleSourceFallbackNotice(HomeFeedSource.WEB, HomeFeedSource.MOBILE),
        )
    }

    @Test
    fun `logged-in recommend response filters unsupported ad cards and keeps valid videos`() {
        val raw = """
            {
              "code": 0,
              "message": "0",
              "data": {
                "item": [
                  {
                    "id": 1001,
                    "bvid": "BV1xx411c7mD",
                    "cid": 2001,
                    "goto": "av",
                    "pic": "https://i0.hdslb.com/bfs/archive/test.jpg",
                    "title": "Logged-in Recommend Video",
                    "duration": 180,
                    "pubdate": 1700000000,
                    "owner": { "mid": 99, "name": "Creator", "face": "https://i0.hdslb.com/face.jpg" },
                    "stat": { "view": 10000, "like": 500, "danmaku": 120 }
                  },
                  {
                    "id": 1002,
                    "bvid": "BV1ad411c7mD",
                    "goto": "ad",
                    "card_type": "cm",
                    "title": "Ad Card"
                  }
                ]
              }
            }
        """.trimIndent()
        val parsed = json.decodeFromString<RecommendResponse>(raw)
        val items = parsed.data?.item.orEmpty()
        val videos = items.filter { it.isSupportedRecommendation }.map { it.toVideoItem() }.filter { it.bvid.isNotEmpty() }

        assertEquals(1, videos.size)
        assertEquals("BV1xx411c7mD", videos.single().bvid)
        assertEquals("Logged-in Recommend Video", videos.single().title)
        assertEquals(99L, videos.single().owner.mid)
    }
}
