package com.android.purebilibili.sharedfeature

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.PluginFeatureHooks
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.cache.PlayUrlCache
import com.android.purebilibili.core.events.BrandSuccessEvents
import com.android.purebilibili.core.events.BrandSuccessKind
import com.android.purebilibili.core.filter.keepsVideo
import com.android.purebilibili.core.network.CoreDataActionEvents
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.JsExecutionRequest
import com.android.purebilibili.core.platform.JsSandboxHostBridge
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.LocalNetworkDiscovery
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformJsSandboxEngine
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.refresh.WatchLaterRefreshBus
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.ContentVideoSurface
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.legacyRouteToBiliPaiNavKey
import com.android.purebilibili.navigation3.toLegacyRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class SharedFeatureFoundationTest {

    @Test
    fun `SharedFeatureInit wires CoreDataActionEvents to event buses`() = runTest {
        SharedFeatureInit.ensureWired()

        var watchLaterTicks = 0
        val wlJob = launch {
            WatchLaterRefreshBus.changes.first()
            watchLaterTicks++
        }
        val favJob = launch {
            val event = BrandSuccessEvents.events.first()
            assertEquals(BrandSuccessKind.FAVORITE, event.kind)
        }
        testScheduler.advanceUntilIdle()

        CoreDataActionEvents.onWatchLaterChanged?.invoke()
        CoreDataActionEvents.onFavoriteSaved?.invoke()
        testScheduler.advanceUntilIdle()

        assertEquals(1, watchLaterTicks)
        wlJob.cancel()
        favJob.cancel()
    }

    @Test
    fun `PlatformJsSandboxEngine executes QuickJS and Jsoup bridge on desktop`() = runTest {
        val engine = PlatformJsSandboxEngine.create(PlatformContext.Default)
        val logs = mutableListOf<String>()
        val bridge = object : JsSandboxHostBridge {
            override suspend fun httpGet(url: String, headers: Map<String, String>) = ""
            override suspend fun httpPost(url: String, body: String, headers: Map<String, String>) = ""
            override fun parseHtmlJson(html: String, cssSelector: String?) = "[]"
            override fun storageGet(namespace: String, key: String): String? = null
            override fun storageSet(namespace: String, key: String, value: String) = Unit
            override fun storageRemove(namespace: String, key: String) = Unit
            override fun log(level: String, message: String) {
                logs.add("$level:$message")
            }
        }

        val result = engine.evaluate(
            request = JsExecutionRequest(
                script = """
                    console.log("hello quickjs");
                    const parsed = __jsoup.select("<div><span>BiliPai</span></div>", "span");
                    JSON.stringify({ sum: 20 + 22, text: parsed });
                """.trimIndent(),
                entryCall = "main",
            ),
            hostBridge = bridge,
        )

        assertTrue(result.success, "QuickJS failed: ${result.errorMessage}")
        assertTrue(result.jsonPayload.orEmpty().contains("42"))
        assertTrue(result.jsonPayload.orEmpty().contains("BiliPai"))
        assertTrue(logs.any { it.contains("hello quickjs") })
    }

    @Test
    fun `BiliPaiNavKey serialization and legacy route roundtrip work`() {
        val json = Json { encodeDefaults = true }
        val key: BiliPaiNavKey = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PLAYBACK_QUALITY)
        val encoded = json.encodeToString(BiliPaiNavKey.serializer(), key)
        val decoded = json.decodeFromString(BiliPaiNavKey.serializer(), encoded)
        assertEquals(key, decoded)

        val videoKey = BiliPaiNavKey.VideoDetail(bvid = "BV1xx411c7mD", cid = 12345L)
        val route = videoKey.toLegacyRoute()
        val parsed = legacyRouteToBiliPaiNavKey(route)
        assertTrue(parsed is BiliPaiNavKey.VideoDetail)
        assertEquals("BV1xx411c7mD", (parsed as BiliPaiNavKey.VideoDetail).bvid)
    }

    @Test
    fun `SettingsManager and portable KeyValueStore persist inside custom portable data root`(@TempDir tempDir: Path) = runTest {
        val storage = AppPaths.resolve(overrideDataDir = tempDir.toAbsolutePath().toString())
        val ctx = PlatformContext(storage)
        val downloadPath = SettingsManager.getDefaultDownloadPath(ctx)
        assertTrue(downloadPath.startsWith(storage.rootDir))

        val store = KeyValueStoreFactory.open(ctx, "test_prefs")
        store.edit().putInt("k_int", 77).putBoolean("k_bool", true).commit()
        assertEquals(77, store.getInt("k_int", 0))
        assertTrue(store.getBoolean("k_bool", false))

        SettingsManager.setAutoPlay(ctx, false)
        assertFalse(SettingsManager.getAutoPlaySync(ctx))
        SettingsManager.setAutoPlay(ctx, true)
        assertTrue(SettingsManager.getAutoPlaySync(ctx))
    }

    @Test
    fun `ContentVideoFilter and LocalNetworkDiscovery and CoreFeatureRuntime work`() {
        val snapshot = ContentFilterSnapshot(
            keywordFilteringEnabled = true,
            scopes = setOf(ContentFilterScope.VIDEO),
            keywords = listOf("剧透"),
        )
        assertFalse(
            snapshot.keepsVideo(
                bvid = "BV1test",
                aid = 1L,
                title = "结局剧透预警",
                mid = 100L,
                author = "tester",
                surface = ContentVideoSurface.RECOMMEND,
            )
        )
        assertTrue(
            snapshot.keepsVideo(
                bvid = "BV2test",
                aid = 2L,
                title = "技术分享",
                mid = 100L,
                author = "tester",
                surface = ContentVideoSurface.RECOMMEND,
            )
        )

        val ifaces = LocalNetworkDiscovery.listIpv4Interfaces(PlatformContext.Default)
        assertNotNull(ifaces)
        assertEquals("default", PluginFeatureHooks.defaultCdnServiceStorageValueProvider())
        assertTrue(CoreFeatureRuntime.versionName.isNotBlank())
        PlayUrlCache.clear()
        assertEquals(0, PlayUrlCache.size())
    }
}
