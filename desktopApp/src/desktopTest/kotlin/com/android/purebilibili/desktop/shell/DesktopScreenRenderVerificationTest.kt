package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.performance.ProvideRuntimeVisualGuard
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.desktop.DesktopAppTheme
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.desktop.Win10Compatibility
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.skia.Bitmap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopScreenRenderVerificationTest {

    private fun bootstrapDesktopTestContext(tempRoot: java.nio.file.Path): PlatformContext {
        val storage = PortableDataPaths.resolve(overrideDataDir = tempRoot.toString())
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
        AppRuntimeContext.set(ctx)
        CoreFeatureRuntime.isDebugBuild = false
        SharedFeatureInit.ensureWired()
        TokenManager.init(ctx)
        ContentFilterRules.prepareProcessCollector()
        runBlocking {
            withTimeoutOrNull(500L) {
                ContentFilterRules.collect(ctx, flowOf(emptySet()))
            }
        }
        return ctx
    }

    private fun collectVisibleTexts(owners: Collection<androidx.compose.ui.semantics.SemanticsOwner>): List<String> {
        val texts = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            if (SemanticsProperties.Text in node.config) {
                node.config[SemanticsProperties.Text].forEach { annotated ->
                    val t = annotated.text.trim()
                    if (t.isNotEmpty()) texts += t
                }
            }
            node.children.forEach(::walk)
        }
        owners.forEach { walk(it.rootSemanticsNode) }
        return texts
    }

    private fun sampleAverageLuminance(image: org.jetbrains.skia.Image): Double {
        val bitmap = Bitmap.makeFromImage(image)
        var sum = 0.0
        var count = 0
        val step = 16
        for (y in 0 until bitmap.height step step) {
            for (x in 0 until bitmap.width step step) {
                val color = bitmap.getColor(x, y)
                val r = ((color ushr 16) and 0xFF) / 255.0
                val g = ((color ushr 8) and 0xFF) / 255.0
                val b = (color and 0xFF) / 255.0
                sum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                count++
            }
        }
        return if (count == 0) 0.0 else sum / count
    }

    @Test
    fun `desktop sdk level and light theme defaults support liquid glass and white background`() {
        assertTrue(platformSdkInt() >= 33, "Desktop platformSdkInt() must be >= 33 for Haze/LiquidGlass")
        assertTrue(Win10Compatibility.probeWindowsAppsUseLightTheme(osName = "Linux"))
        val lightDefaults = AppThemeSettings(themeMode = AppThemeMode.FOLLOW_SYSTEM)
        assertEquals(AppThemeMode.FOLLOW_SYSTEM, lightDefaults.themeMode)
    }

    @Test
    fun `all primary screens and every settings subroute render non-empty light UI without crashing`() {
        val buildTmp = Paths.get("build", "tmp").also { Files.createDirectories(it) }
        val tempRoot = Files.createTempDirectory(buildTmp, "bilipai-render-test")
        val testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        val storage = PortableDataPaths.resolve(overrideDataDir = tempRoot.toString())
        val controller = DesktopPlayerSessionController.createDefault(
            headless = true,
            storageConfig = storage,
        )
        try {
            val ctx = bootstrapDesktopTestContext(tempRoot)
            assertNotNull(ContentFilterRules.current.value, "ContentFilterRules must emit non-null snapshot at startup")

            val powerController = DesktopPowerController()
            val routesToRender = buildList<BiliPaiNavKey> {
                add(BiliPaiNavKey.MainHost)
                add(BiliPaiNavKey.Dynamic)
                add(BiliPaiNavKey.History)
                add(BiliPaiNavKey.ListenVideo)
                add(BiliPaiNavKey.Profile)
                add(BiliPaiNavKey.Settings)
                SettingsRootCategory.entries.forEach { category ->
                    add(BiliPaiNavKey.SettingsCategory(category))
                }
                add(BiliPaiNavKey.SettingsSearch)
                add(BiliPaiNavKey.AppearanceSettings)
                add(BiliPaiNavKey.HomeSettings)
                add(BiliPaiNavKey.IconSettings)
                add(BiliPaiNavKey.AnimationSettings)
                add(BiliPaiNavKey.PlaybackSettings)
                add(BiliPaiNavKey.PermissionSettings)
                add(BiliPaiNavKey.SpacePrivacySettings)
                add(BiliPaiNavKey.LoginActivitySettings)
                add(BiliPaiNavKey.MessageNotificationSettings)
                add(BiliPaiNavKey.CustomPushSettings)
                add(BiliPaiNavKey.BottomBarSettings)
                add(BiliPaiNavKey.SettingsShare)
                add(BiliPaiNavKey.WebDavBackup)
                add(BiliPaiNavKey.TipsSettings)
                add(BiliPaiNavKey.KeyboardShortcutsSettings)
                add(BiliPaiNavKey.GamepadControlSettings)
                add(BiliPaiNavKey.ProcessMemory)
                add(BiliPaiNavKey.PerformanceHistory)
                add(BiliPaiNavKey.OpenSourceLicenses)
                add(BiliPaiNavKey.PluginsSettings())
                add(BiliPaiNavKey.BuiltinPluginSettings("ad_filter"))
                add(BiliPaiNavKey.ContentFilterHistory)
                add(BiliPaiNavKey.PluginSkinCatalog)
                add(BiliPaiNavKey.Onboarding)
            }

            val failures = mutableListOf<String>()
            routesToRender.forEachIndexed { idx, route ->
                val scene = ImageComposeScene(
                    width = 1280,
                    height = 780,
                    density = Density(1f),
                    coroutineContext = testDispatcher,
                ) {
                    DesktopAppTheme(
                        platformContext = ctx,
                        appThemeSettings = AppThemeSettings(themeMode = AppThemeMode.LIGHT),
                        useDarkTheme = false,
                        appThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
                        homeSettings = SettingsManager.getInitialHomeSettings(),
                    ) {
                        ProvideDesktopPowerSavingLocals(
                            powerState = powerController.state.value,
                            baseThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val layoutSpec = DesktopAdaptiveLayoutPolicy.resolveLayoutSpec(maxWidth)
                                val adaptiveInfo = DesktopAdaptiveLayoutPolicy.resolveAdaptiveInfo(maxWidth, maxHeight)
                                ProvideRuntimeVisualGuard(adaptiveInfo.windowSizeClass.widthSizeClass) {
                                    CompositionLocalProvider(
                                        LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
                                        LocalAppWindowAdaptiveInfo provides adaptiveInfo,
                                        LocalBottomBarVisible provides false,
                                        LocalBottomBarContentPadding provides 0.dp,
                                        LocalSetBottomBarVisible provides { _ -> },
                                    ) {
                                        DesktopFeatureRouteHost(
                                            currentKey = route,
                                            controller = controller,
                                            powerController = powerController,
                                            layoutSpec = layoutSpec,
                                            pipActive = false,
                                            narrowPaneTab = DesktopNarrowPaneTab.VIDEO,
                                            onNarrowPaneTabChange = {},
                                            dualPaneSideTab = DesktopDualPaneSideTab.COMMENTS,
                                            onDualPaneSideTabChange = {},
                                            onRestoreFromPiP = {},
                                            onRequestFullscreenToggle = {},
                                            onNavigate = {},
                                            onReplaceTop = {},
                                            onBack = {},
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                try {
                    scene.render(nanoTime = (idx + 1) * 16_000_000L)
                    if (route == BiliPaiNavKey.Profile) {
                        Thread.sleep(200L)
                    }
                    val img = scene.render(nanoTime = (idx + 1) * 32_000_000L)
                    val texts = collectVisibleTexts(scene.semanticsOwners)
                    val lum = sampleAverageLuminance(img)
                    if (texts.isEmpty()) {
                        failures += "${route.routeBase}($route): zero text nodes (lum=$lum)"
                    } else if (lum <= 0.55) {
                        failures += "${route.routeBase}($route): dark render in Light mode (lum=$lum, texts=${texts.take(3)})"
                    }
                } catch (t: Throwable) {
                    failures += "${route.routeBase}($route): THROW ${t::class.simpleName}: ${t.message}"
                } finally {
                    scene.close()
                }
            }
            assertTrue(
                failures.isEmpty(),
                "Render failures (${failures.size}):\n" + failures.joinToString("\n"),
            )
        } finally {
            controller.close()
            Dispatchers.resetMain()
            tempRoot.toFile().deleteRecursively()
        }
    }
}
