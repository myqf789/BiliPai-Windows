package com.android.purebilibili.desktop

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.feature.settings.AppUpdateAsset
import com.android.purebilibili.feature.settings.AppUpdateMirror
import com.android.purebilibili.feature.settings.currentAppVersionCode
import com.android.purebilibili.feature.settings.currentAppVersionName
import com.android.purebilibili.feature.settings.currentOfficialGithubUrl
import com.android.purebilibili.feature.settings.resolveAppUpdateMirrorUrl
import com.android.purebilibili.feature.settings.selectPreferredAppUpdateAsset
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopVersionAndUpdatePolicyTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `desktop bootstrap binds v0_11_8 version and BiliPai-Windows GitHub update target`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-update-policy-test")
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

            assertTrue(CoreFeatureRuntime.isDesktopRuntime)
            assertEquals("0.11.8", currentAppVersionName())
            assertEquals(642, currentAppVersionCode())
            assertEquals("https://github.com/myqf789/BiliPai-Windows/", currentOfficialGithubUrl())

            val msiUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.8/BiliPai-0.11.8.msi"
            assertEquals(
                "https://ghfast.top/$msiUrl",
                resolveAppUpdateMirrorUrl(AppUpdateMirror.GHFAST, "", msiUrl),
            )
        } finally {
            runCatching { tempDir.toFile().deleteRecursively() }
        }
    }

    @Test
    fun `desktop update asset selector recognizes Windows MSI and Portable ZIP and prefers MSI`() {
        val assets = listOf(
            AppUpdateAsset(
                name = "Source code (zip)",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/archive/refs/tags/v0.11.8.zip",
                sizeBytes = 12_000_000L,
                contentType = "application/zip",
            ),
            AppUpdateAsset(
                name = "BiliPai-Win10-x64-portable.zip",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.8/BiliPai-Win10-x64-portable.zip",
                sizeBytes = 248312024L,
                contentType = "application/zip",
            ),
            AppUpdateAsset(
                name = "BiliPai-0.11.8.msi",
                downloadUrl = "https://github.com/myqf789/BiliPai-Windows/releases/download/v0.11.8/BiliPai-0.11.8.msi",
                sizeBytes = 249758670L,
                contentType = "application/x-msi",
            ),
        )
        assertFalse(assets[0].isWindowsDesktopPackage)
        assertTrue(assets[1].isWindowsDesktopPackage)
        assertTrue(assets[2].isWindowsDesktopPackage)

        val preferred = selectPreferredAppUpdateAsset(assets, desktopRuntime = true)
        assertNotNull(preferred)
        assertEquals("BiliPai-0.11.8.msi", preferred.name)

        val iconStream = DesktopRuntimeBootstrap::class.java.classLoader?.getResourceAsStream("bilipai-icon.png")
        assertNotNull(iconStream, "Bundled bilipai-icon.png resource must exist on classpath")
        iconStream.close()
    }
}
