package com.android.purebilibili.desktop.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.HomeFeedCardWidthPreset
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.performance.ProvideRuntimeVisualGuard
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.desktop.DesktopAppTheme
import com.android.purebilibili.desktop.DesktopRuntimeBootstrap
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.desktop.Win10Compatibility
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.power.ProvideDesktopPowerSavingLocals
import com.android.purebilibili.feature.home.components.CategoryTabRow
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.featureString
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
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
        DesktopRuntimeBootstrap.initialize(
            appPlatformContext = ctx,
            applyVisualDefaults = true,
            collectContentFilterRulesFlow = false,
            prewarmNetworkStorage = false,
        )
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

    private fun findFirstTextNode(
        owners: Collection<androidx.compose.ui.semantics.SemanticsOwner>,
        targetText: String,
    ): SemanticsNode? {
        fun walk(node: SemanticsNode): SemanticsNode? {
            if (SemanticsProperties.Text in node.config &&
                node.config[SemanticsProperties.Text].any { it.text.trim() == targetText }
            ) {
                return node
            }
            for (child in node.children) {
                val match = walk(child)
                if (match != null) return match
            }
            return null
        }
        for (owner in owners) {
            val match = walk(owner.rootSemanticsNode)
            if (match != null) return match
        }
        return null
    }

    @Test
    fun `home top tab floating dock in liquid glass mode renders visible glyphs for selected tab`() {
        val buildTmp = Paths.get("build", "tmp").also { Files.createDirectories(it) }
        val tempRoot = Files.createTempDirectory(buildTmp, "bilipai-top-tab-dock-render-test")
        val testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            val ctx = bootstrapDesktopTestContext(tempRoot)
            val powerController = DesktopPowerController()
            val scene = ImageComposeScene(
                width = 720,
                height = 160,
                density = Density(1f),
                coroutineContext = testDispatcher,
            ) {
                DesktopAppTheme(
                    platformContext = ctx,
                    appThemeSettings = AppThemeSettings(
                        themeMode = AppThemeMode.LIGHT,
                        uiStyle = AppUiStyle.MIUIX,
                    ),
                    useDarkTheme = false,
                    appThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
                    homeSettings = SettingsManager.getInitialHomeSettings().copy(
                        isTopBarLiquidGlassEnabled = true,
                    ),
                ) {
                    ProvideDesktopPowerSavingLocals(
                        powerState = powerController.state.value,
                        baseThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val adaptiveInfo = DesktopAdaptiveLayoutPolicy.resolveAdaptiveInfo(maxWidth, maxHeight)
                            ProvideRuntimeVisualGuard(adaptiveInfo.windowSizeClass.widthSizeClass) {
                                CompositionLocalProvider(
                                    LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
                                    LocalAppWindowAdaptiveInfo provides adaptiveInfo,
                                    LocalBottomBarVisible provides false,
                                    LocalBottomBarContentPadding provides 0.dp,
                                    LocalSetBottomBarVisible provides { _ -> },
                                ) {
                                    val backdrop = rememberLayerBackdrop()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .layerBackdrop(backdrop)
                                                .background(Color.White),
                                        )
                                        CategoryTabRow(
                                            categories = listOf("推荐", "热门", "番剧", "影视", "直播"),
                                            categoryKeys = listOf("RECOMMEND", "HOT", "BANGUMI", "MOVIE", "LIVE"),
                                            selectedIndex = 0,
                                            labelMode = 2,
                                            isLiquidGlassEnabled = true,
                                            miuixBackdrop = backdrop,
                                            isFloatingStyle = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            try {
                // Render multiple frames so layerBackdrop capture and floating dock layout settle.
                scene.render(nanoTime = 16_000_000L)
                scene.render(nanoTime = 32_000_000L)
                val img = scene.render(nanoTime = 48_000_000L)
                val recommendNode = findFirstTextNode(scene.semanticsOwners, "推荐")
                assertNotNull(recommendNode, "Expected semantics node for selected tab '推荐'")
                val bounds = recommendNode!!.boundsInRoot
                assertTrue(
                    bounds.width >= 8f && bounds.height >= 8f,
                    "Expected non-empty bounds for '推荐', got $bounds",
                )

                val bitmap = Bitmap.makeFromImage(img)
                val left = bounds.left.toInt().coerceIn(0, bitmap.width - 1)
                val top = bounds.top.toInt().coerceIn(0, bitmap.height - 1)
                val right = bounds.right.toInt().coerceIn(left + 1, bitmap.width)
                val bottom = bounds.bottom.toInt().coerceIn(top + 1, bitmap.height)

                var minLum = 1.0
                var maxLum = 0.0
                var maxChroma = 0
                for (y in top until bottom) {
                    for (x in left until right) {
                        val c = bitmap.getColor(x, y)
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum
                        val chroma = maxOf(r, g, b) - minOf(r, g, b)
                        if (chroma > maxChroma) maxChroma = chroma
                    }
                }

                var visibleInkPixels = 0
                for (y in top until bottom) {
                    for (x in left until right) {
                        val c = bitmap.getColor(x, y)
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                        val chroma = maxOf(r, g, b) - minOf(r, g, b)
                        if (chroma >= 24 || (maxLum - lum) >= 0.08) {
                            visibleInkPixels++
                        }
                    }
                }
                assertTrue(
                    visibleInkPixels >= 12 && (maxLum - minLum >= 0.08 || maxChroma >= 24),
                    "Selected tab '推荐' must render visible foreground ink pixels (not blank grey/occluded): " +
                        "bounds=$bounds, visibleInkPixels=$visibleInkPixels, minLum=$minLum, maxLum=$maxLum, maxChroma=$maxChroma",
                )
            } finally {
                scene.close()
            }
        } finally {
            Dispatchers.resetMain()
            tempRoot.toFile().deleteRecursively()
        }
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
            runBlocking {
                assertTrue(
                    withTimeoutOrNull(2_000L) {
                        PluginManager.awaitPluginReady("bilipai_feed_filter", awaitContentRules = false)
                        true
                    } == true,
                    "Built-in bilipai_feed_filter plugin must be ready",
                )
                assertTrue(
                    withTimeoutOrNull(2_000L) {
                        PluginManager.awaitPluginReady("adfilter", awaitContentRules = false)
                        true
                    } == true,
                    "Built-in adfilter plugin must be ready",
                )
                assertTrue(
                    PluginManager.pluginsFlow.value.size >= 12,
                    "Expected >= 12 built-in plugins registered, got ${PluginManager.pluginsFlow.value.size}",
                )
            }
            val initialHome = SettingsManager.getInitialHomeSettings()
            assertTrue(initialHome.isHeaderBlurEnabled, "Desktop visual defaults should enable header blur")
            assertTrue(initialHome.isTopBarLiquidGlassEnabled, "Desktop visual defaults should enable top bar Liquid Glass")
            assertTrue(initialHome.isBottomBarLiquidGlassEnabled, "Desktop visual defaults should enable sidebar/dock Liquid Glass")
            assertEquals(HomeFeedCardWidthPreset.WIDE, initialHome.homeFeedCardWidthPreset)
            assertEquals("导航栏位置", featureString("navigation_dock_placement_title", context = ctx))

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
                add(BiliPaiNavKey.BuiltinPluginSettings("adfilter"))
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
