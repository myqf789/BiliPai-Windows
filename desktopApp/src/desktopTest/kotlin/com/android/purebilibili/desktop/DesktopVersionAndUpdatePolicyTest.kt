package com.android.purebilibili.desktop

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.filter.contentFiltered
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.feature.list.HistoryViewModel
import com.android.purebilibili.feature.settings.AppUpdateAsset
import com.android.purebilibili.feature.settings.AppUpdateMirror
import com.android.purebilibili.feature.settings.currentAppVersionCode
import com.android.purebilibili.feature.settings.currentAppVersionName
import com.android.purebilibili.feature.settings.currentOfficialGithubUrl
import com.android.purebilibili.feature.settings.resolveAppUpdateMirrorUrl
import com.android.purebilibili.feature.settings.selectPreferredAppUpdateAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopVersionAndUpdatePolicyTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `desktop bootstrap binds v0_11_9 version, seeds ContentFilterRules, and restores TokenManager`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-update-policy-test")
        val projectionScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val storage = PortableDataPaths.resolve(overrideDataDir = tempDir.toString())
            PortableDataPaths.loadOrInitialize(storage)
            val ctx = PlatformContext(
                PortableStorageConfig(
                    rootDir = storage.rootDir.toString(),
                    configDir = storage.configDir.toString(),
                    dbDir = storage.dbDir.toString(),
                    cacheDir = storage.cacheDir.toString(),
                    imageCacheDir = storage.imageCacheDir.toString(),
                    downloadsDir = storage.downloadsDir.toString(),
                    logsDir = storage.logsDir.toString(),
                    configFile = storage.configFile.toString(),
                )
            )
            DesktopRuntimeBootstrap.initialize(
                appPlatformContext = ctx,
                applyVisualDefaults = false,
                collectContentFilterRulesFlow = true,
                prewarmNetworkStorage = false,
            )

            assertTrue(CoreFeatureRuntime.isDesktopRuntime)
            assertEquals("0.11.9", currentAppVersionName())
            assertEquals(643, currentAppVersionCode())
            assertEquals("https://github.com/myqf789/BiliPai-Windows/", currentOfficialGithubUrl())
            assertTrue(TokenManager.sessionRestored.value, "TokenManager session backup restore must complete during bootstrap")
            assertNotNull(ContentFilterRules.current.value, "ContentFilterRules.current must be non-null immediately after bootstrap")

            // HomeViewModel & DynamicViewModel rely on StateFlow.contentFiltered; verify it emits updates without deadlocking.
            val rawFeedState = MutableStateFlow(listOf("BV1alpha", "BV1beta"))
            val projectedState = rawFeedState.contentFiltered(projectionScope) { items, _ -> items }
            rawFeedState.value = listOf("BV1alpha", "BV1beta", "BV1gamma")
            val emitted = runBlocking {
                withTimeout(2_000L) {
                    projectedState.first { it.size == 3 }
                }
            }
            assertEquals(listOf("BV1alpha", "BV1beta", "BV1gamma"), emitted)

            val msiUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.9/BiliPai-0.11.9.msi"
            assertEquals(
                "https://ghfast.top/$msiUrl",
                resolveAppUpdateMirrorUrl(AppUpdateMirror.GHFAST, "", msiUrl),
            )
        } finally {
            projectionScope.cancel()
            runCatching { tempDir.toFile().deleteRecursively() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `history view model enters browsing session only when activated and is idempotent within same session`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-history-session-test")
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            val storage = PortableDataPaths.resolve(overrideDataDir = tempDir.toString())
            PortableDataPaths.loadOrInitialize(storage)
            val ctx = PlatformContext(
                PortableStorageConfig(
                    rootDir = storage.rootDir.toString(),
                    configDir = storage.configDir.toString(),
                    dbDir = storage.dbDir.toString(),
                    cacheDir = storage.cacheDir.toString(),
                    imageCacheDir = storage.imageCacheDir.toString(),
                    downloadsDir = storage.downloadsDir.toString(),
                    logsDir = storage.logsDir.toString(),
                    configFile = storage.configFile.toString(),
                )
            )
            DesktopRuntimeBootstrap.initialize(
                appPlatformContext = ctx,
                applyVisualDefaults = false,
                collectContentFilterRulesFlow = false,
                prewarmNetworkStorage = false,
            )

            val vm = HistoryViewModel()
            val sessionField = HistoryViewModel::class.java.getDeclaredField("historyPagingSession").apply {
                isAccessible = true
            }
            assertTrue(sessionField.get(vm) == null, "HistoryViewModel does not start paging before enterBrowsingSession")

            vm.enterBrowsingSession()
            val firstSession = sessionField.get(vm)
            assertNotNull(firstSession, "First enterBrowsingSession must create historyPagingSession")

            vm.enterBrowsingSession()
            assertTrue(
                sessionField.get(vm) === firstSession,
                "Repeated enterBrowsingSession within same session must reuse existing paging session",
            )
        } finally {
            Dispatchers.resetMain()
            runCatching { tempDir.toFile().deleteRecursively() }
        }
    }

    @Test
    fun `desktop update asset selector recognizes Windows MSI and Portable ZIP and prefers MSI`() {
        val assets = listOf(
            AppUpdateAsset(
                name = "Source code (zip)",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/archive/refs/tags/v0.11.9.zip",
                sizeBytes = 12_000_000L,
                contentType = "application/zip",
            ),
            AppUpdateAsset(
                name = "BiliPai-Win10-x64-portable.zip",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.9/BiliPai-Win10-x64-portable.zip",
                sizeBytes = 248312024L,
                contentType = "application/zip",
            ),
            AppUpdateAsset(
                name = "BiliPai-0.11.9.msi",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.9/BiliPai-0.11.9.msi",
                sizeBytes = 249758670L,
                contentType = "application/x-msi",
            ),
        )
        assertFalse(assets[0].isWindowsDesktopPackage)
        assertTrue(assets[1].isWindowsDesktopPackage)
        assertTrue(assets[2].isWindowsDesktopPackage)

        val preferred = selectPreferredAppUpdateAsset(assets, desktopRuntime = true)
        assertNotNull(preferred)
        assertEquals("BiliPai-0.11.9.msi", preferred.name)

        val iconStream = DesktopRuntimeBootstrap::class.java.classLoader?.getResourceAsStream("bilipai-icon.png")
        assertNotNull(iconStream, "Bundled bilipai-icon.png resource must exist on classpath")
        iconStream.close()
    }
}
