package com.android.purebilibili.desktop

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.android.purebilibili.core.network.policy.GithubMirrorSettings
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.plugin.skin.rememberUiSkinState
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.resolveEffectiveHomeSettings
import com.android.purebilibili.core.theme.LocalDisplayMetricsSnapshot
import com.android.purebilibili.core.theme.PureBiliBiliTheme
import com.android.purebilibili.core.theme.ThemeSwitchSnapshotHost
import com.android.purebilibili.core.theme.buildDisplayMetricsSnapshot
import com.android.purebilibili.core.theme.rememberScheduledDarkTheme
import com.android.purebilibili.core.theme.withDensityScale
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalCommentHideSearchKeywords
import com.android.purebilibili.core.ui.LocalCommentIpLocationEnabled
import com.android.purebilibili.core.ui.LocalCommentReplyPreviewVisible
import com.android.purebilibili.core.ui.LocalCommentSexEnabled
import com.android.purebilibili.core.ui.LocalDetailedCommentTimeEnabled
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.LocalMainHazeState
import com.android.purebilibili.core.ui.LocalSubReplyPreviewLikesEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalWallpaperHazeState
import com.android.purebilibili.core.ui.blur.ProvideUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.common.ProvideAppTextSelectionHost
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.store.home.HomeWallpaperSelection
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperUri
import com.android.purebilibili.core.ui.wallpaper.LocalHomeWallpaperSelection
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.player.DesktopPlayerSmokeRunner
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.desktop.shell.DesktopPiPWindow
import com.android.purebilibili.desktop.shell.DesktopShellScreen
import com.android.purebilibili.desktop.shell.ProvideDesktopViewModelOwner
import com.android.purebilibili.desktop.shell.Win10NativeWindowSupport
import com.android.purebilibili.desktop.shell.Win10SnapSide
import com.android.purebilibili.desktop.tray.DesktopTrayController
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.home.components.LiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardDynamicTintEnabled
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardFixedBlurEnabled
import com.android.purebilibili.feature.home.components.cards.LocalHomeCardFrostedGlassEnabled
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.feature.home.resolveHomeWallpaperUri
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.LocalSettingsThemeConfiguration
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.android.purebilibili.feature.settings.resolveThemePreferenceState
import com.android.purebilibili.plugin.sdk.DesktopPluginPlatformContext
import com.android.purebilibili.plugin.sdk.PluginPlatformContext
import java.awt.Dimension
import java.awt.Frame
import javax.imageio.ImageIO
import kotlin.math.roundToInt
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val storageConfig = PortableDataPaths.loadOrInitialize()
    val logger = DesktopLogging.initialize(storageConfig.logsDir)
    val coreStorageConfig = com.android.purebilibili.core.platform.PortableStorageConfig(
        rootDir = storageConfig.rootDir.toString(),
        configDir = storageConfig.configDir.toString(),
        dbDir = storageConfig.dbDir.toString(),
        cacheDir = storageConfig.cacheDir.toString(),
        imageCacheDir = storageConfig.imageCacheDir.toString(),
        downloadsDir = storageConfig.downloadsDir.toString(),
        logsDir = storageConfig.logsDir.toString(),
        configFile = storageConfig.configFile.toString(),
    )
    AppRuntimeContext.set(PlatformContext(coreStorageConfig))
    com.android.purebilibili.core.util.CoreLogger.sink = { tag, message ->
        logger.info("[$tag] $message")
    }
    val appPlatformContext = AppRuntimeContext.require()
    DesktopRuntimeBootstrap.initialize(appPlatformContext = appPlatformContext)
    val runtimePolicy = Win10Compatibility.resolveRuntimePolicy()
    DesktopCoilConfig.configure(storageConfig.imageCacheDir)

    val pluginContext: PluginPlatformContext = DesktopPluginPlatformContext
    val mirrorDefaults = GithubMirrorSettings()
    val speedOptionsCount = DEFAULT_PLAYBACK_SPEED_OPTIONS.size

    logger.info(
        "BiliPai Desktop bootstrap: os=${runtimePolicy.osName} ${runtimePolicy.osVersion} (${runtimePolicy.osArch}), " +
            "build=${runtimePolicy.buildInfo.buildNumber}, " +
            "darkAttr=${runtimePolicy.darkTitleBarDwmAttribute}, " +
            "micaEnabled=${runtimePolicy.enableWin11MicaBackdrop}, " +
            "dataDir=${storageConfig.rootDir}, " +
            "coilMemLimitMb=${DesktopCoilConfig.DEFAULT_MEMORY_CACHE_MAX_BYTES / (1024 * 1024)}, " +
            "pluginCtx=${pluginContext::class.simpleName}, " +
            "mirrorSource=${mirrorDefaults.source}, speedOptions=$speedOptionsCount"
    )
    println("BiliPai portable data root: ${storageConfig.rootDir}")
    println("BiliPai portable config file: ${storageConfig.configFile}")

    if ("--headless-check" in args) {
        System.out.flush()
        System.err.flush()
        exitProcess(0)
    }

    if ("--smoke-player" in args) {
        val exitCode = runCatching {
            val diag = DesktopPlayerSmokeRunner.run(storageConfig)
            logger.info(
                "Smoke Verification PASSED: mpvApi=${diag.mpvApiVersion}, " +
                    "shaders=${diag.anime4kShaderCount}, " +
                    "danmaku=${diag.danmakuCount}/${diag.assRenderedCount}, " +
                    "subtitles=${diag.subtitleCueCount}, " +
                    "listenMode=${diag.listenModeVid}/${diag.listenModeVo}->${diag.restoredVid}, " +
                    "rssBytes=${diag.processRssBytes}, cpuMs=${diag.processCpuMs}"
            )
            0
        }.getOrElse { error ->
            logger.severe("Smoke Verification FAILED: ${error.message}")
            error.printStackTrace()
            1
        }
        System.out.flush()
        System.err.flush()
        exitProcess(exitCode)
    }

    application {
        val platformContext = remember { AppRuntimeContext.require() }
        val initialThemeSettings = remember(platformContext) {
            SettingsManager.getInitialAppThemeSettings(platformContext)
        }
        val appThemeSettings by remember(platformContext) {
            SettingsManager.getAppThemeSettings(platformContext)
        }.collectAsState(initial = initialThemeSettings)
        val initialThemeConfig = remember { SettingsManager.getInitialAppThemeConfig() }
        val appThemeConfig by remember(platformContext) {
            SettingsManager.getAppThemeConfig(platformContext)
        }.collectAsState(initial = initialThemeConfig)
        val initialHomeSettings = remember { SettingsManager.getInitialHomeSettings() }
        val homeSettings by remember(platformContext) {
            SettingsManager.getHomeSettings(platformContext)
        }.collectAsState(initial = initialHomeSettings)
        val systemInDark = remember {
            !Win10Compatibility.probeWindowsAppsUseLightTheme()
        }
        val scheduledDarkTheme = rememberScheduledDarkTheme(
            enabled = appThemeSettings.darkThemeSchedule.enabled,
            schedule = appThemeSettings.darkThemeSchedule,
        )
        val themePreferenceState = resolveThemePreferenceState(
            themeMode = appThemeSettings.themeMode,
            darkThemeStyle = appThemeSettings.darkThemeStyle,
            systemInDark = systemInDark,
            scheduledDarkTheme = scheduledDarkTheme.takeIf { appThemeSettings.darkThemeSchedule.enabled },
        )
        val useDarkTheme = themePreferenceState.useDarkTheme
        LaunchedEffect(platformContext) {
            DownloadManager.init(platformContext)
        }

        val powerController = remember { DesktopPowerController() }
        val controller = remember {
            DesktopPlayerSessionController.createDefault(
                headless = false,
                storageConfig = storageConfig,
            )
        }
        var mainWindowVisible by remember { mutableStateOf(true) }
        var pipActive by remember { mutableStateOf(false) }

        val windowState = rememberWindowState(width = 1280.dp, height = 780.dp)
        val trayController = remember(powerController, controller) {
            DesktopTrayController(
                powerController = powerController,
                playerController = controller,
                onShowMainWindow = {
                    mainWindowVisible = true
                    windowState.isMinimized = false
                },
                onHideMainWindow = {
                    mainWindowVisible = false
                },
                onTogglePiP = {
                    pipActive = !pipActive
                },
                onExitApp = {
                    controller.close()
                    exitApplication()
                },
            )
        }

        DisposableEffect(controller, trayController) {
            trayController.start()
            onDispose {
                trayController.close()
                controller.close()
            }
        }

        val uiState by controller.uiState.collectAsState()
        val appWindowIconPainter = remember {
            runCatching {
                DesktopRuntimeBootstrap::class.java.classLoader
                    ?.getResourceAsStream("bilipai-icon.png")
                    ?.use(ImageIO::read)
                    ?.toComposeImageBitmap()
                    ?.let(::BitmapPainter)
            }.getOrNull()
        }
        var lastWindowedPlacement by remember {
            mutableStateOf(
                windowState.placement.takeUnless { it == WindowPlacement.Fullscreen }
                    ?: WindowPlacement.Floating
            )
        }
        val applyFullscreenPlacement: (Boolean) -> Unit = { fullscreen ->
            if (fullscreen) {
                if (windowState.placement != WindowPlacement.Fullscreen) {
                    lastWindowedPlacement = windowState.placement
                    windowState.placement = WindowPlacement.Fullscreen
                }
            } else if (windowState.placement == WindowPlacement.Fullscreen) {
                windowState.placement = lastWindowedPlacement
            }
        }
        LaunchedEffect(uiState.isFullscreen) {
            applyFullscreenPlacement(uiState.isFullscreen)
        }

            Window(
                onCloseRequest = {
                    trayController.close()
                    controller.close()
                    exitApplication()
                },
                visible = mainWindowVisible,
                state = windowState,
                title = "BiliPai",
                icon = appWindowIconPainter,
                undecorated = true,
                resizable = true,
            ) {
                LaunchedEffect(window, runtimePolicy.buildInfo) {
                    window.minimumSize = Dimension(640, 480)
                    Win10NativeWindowSupport.installBorderlessAeroSnap(window)
                }
                LaunchedEffect(window, useDarkTheme, runtimePolicy.buildInfo) {
                    Win10NativeWindowSupport.applyDarkTitleBar(
                        window = window,
                        dark = useDarkTheme,
                        buildInfo = runtimePolicy.buildInfo,
                    )
                }

                LaunchedEffect(mainWindowVisible, window) {
                    if (mainWindowVisible) {
                        runCatching {
                            window.toFront()
                            window.requestFocus()
                        }
                    }
                }

                DesktopAppTheme(
                    platformContext = platformContext,
                    appThemeSettings = appThemeSettings,
                    appThemeConfig = appThemeConfig,
                    homeSettings = homeSettings,
                    useDarkTheme = useDarkTheme,
                    useAmoledDarkTheme = themePreferenceState.useAmoledDarkTheme,
                ) {
                    Surface {
                        DesktopShellScreen(
                            controller = controller,
                            powerController = powerController,
                            appThemeConfig = appThemeConfig,
                            homeSettings = homeSettings,
                            runtimePolicy = runtimePolicy,
                            storageConfig = storageConfig,
                            window = window,
                            windowState = windowState,
                            pipActive = pipActive,
                            onTogglePiP = { pipActive = !pipActive },
                            onMinimizeToTray = { trayController.minimizeToTray() },
                            onMinimizeWindow = {
                                windowState.isMinimized = true
                                runCatching { (window as? Frame)?.extendedState = Frame.ICONIFIED }
                            },
                            onToggleMaximize = { Win10NativeWindowSupport.toggleMaximize(windowState) },
                            onSnapLeft = { Win10NativeWindowSupport.snapWindow(windowState, Win10SnapSide.LEFT) },
                            onSnapRight = { Win10NativeWindowSupport.snapWindow(windowState, Win10SnapSide.RIGHT) },
                            onRequestFullscreenToggle = { fullscreen ->
                                applyFullscreenPlacement(fullscreen)
                            },
                            onCloseWindow = {
                                trayController.close()
                                controller.close()
                                exitApplication()
                            },
                        )
                    }
                }
            }

            if (pipActive) {
                DesktopAppTheme(
                    platformContext = platformContext,
                    appThemeSettings = appThemeSettings,
                    appThemeConfig = appThemeConfig,
                    homeSettings = homeSettings,
                    useDarkTheme = useDarkTheme,
                    useAmoledDarkTheme = themePreferenceState.useAmoledDarkTheme,
                ) {
                DesktopPiPWindow(
                    controller = controller,
                    onRestoreToMainWindow = {
                        pipActive = false
                        if (!mainWindowVisible) {
                            trayController.restoreFromTray()
                        }
                    },
                    onClosePiP = {
                        pipActive = false
                    },
                )
            }
        }
    }
}

@Composable
fun DesktopAppTheme(
    platformContext: PlatformContext,
    appThemeSettings: AppThemeSettings,
    useDarkTheme: Boolean,
    appThemeConfig: AppThemeConfig = SettingsManager.DEFAULT_INITIAL_APP_THEME_CONFIG,
    homeSettings: HomeSettings = SettingsManager.getInitialHomeSettings(),
    useAmoledDarkTheme: Boolean = useDarkTheme && appThemeSettings.darkThemeStyle == DarkThemeStyle.AMOLED,
    content: @Composable () -> Unit,
) {
    val commentDisplaySettings by remember(platformContext) {
        SettingsManager.getCommentDisplaySettings(platformContext)
    }.collectAsState(initial = SettingsManager.CommentDisplaySettings())
    val homeWallpaperSelection by remember(platformContext) {
        SettingsManager.getHomeWallpaperSelection(platformContext)
    }.collectAsState(initial = HomeWallpaperSelection())
    val splashWallpaperUri by remember(platformContext) {
        SettingsManager.getSplashWallpaperUri(platformContext)
    }.collectAsState(initial = "")
    val globalWallpaperUri = remember(homeWallpaperSelection.uri, splashWallpaperUri) {
        resolveHomeWallpaperUri(
            homeWallpaperUri = homeWallpaperSelection.uri,
            splashWallpaperUri = splashWallpaperUri,
        )
    }
    val globalWallpaperVisible = remember(
        homeSettings.homeWallpaperEffectMode,
        homeSettings.homeWallpaperEffectScope,
        globalWallpaperUri,
    ) {
        homeSettings.homeWallpaperEffectMode != HomeWallpaperEffectMode.OFF &&
            homeSettings.homeWallpaperEffectScope == HomeWallpaperEffectScope.GLOBAL &&
            globalWallpaperUri.isNotBlank()
    }
    val effectiveHomeSettings = remember(homeSettings, appThemeConfig) {
        resolveEffectiveHomeSettings(
            homeSettings = homeSettings,
        )
    }
    val liquidGlassRenderConfig = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
        homeSettings.bottomBarLiquidGlassPreset,
        homeSettings.navigationIconCrossScaleEnabled,
    ) {
        LiquidGlassRenderConfig(
            tuning = resolveLiquidGlassTuning(
                progress = homeSettings.liquidGlassProgress,
                advancedSettings = homeSettings.liquidGlassAdvancedSettings,
                readabilityMode = homeSettings.liquidGlassReadabilityMode,
            ),
            preset = homeSettings.bottomBarLiquidGlassPreset,
            navigationIconCrossScaleEnabled = homeSettings.navigationIconCrossScaleEnabled,
        )
    }
    val uiSkinState by rememberUiSkinState(platformContext)
    val mainHazeState = rememberRecoverableHazeState(
        userEnabled = appThemeConfig.headerBlurEnabled || appThemeConfig.liquidGlassEnabled,
        initialBlurEnabled = true,
    )
    val systemReduceMotion = rememberSystemReduceMotion()
    val systemDensity = LocalDensity.current
    val windowContainerSize = LocalWindowInfo.current.containerSize
    val systemDensityDpi = remember(systemDensity.density) {
        (systemDensity.density * 160f).roundToInt().coerceAtLeast(120)
    }
    val smallestScreenWidthDp = remember(windowContainerSize, systemDensity.density) {
        val minPx = minOf(windowContainerSize.width, windowContainerSize.height)
        if (minPx > 0) (minPx / systemDensity.density).roundToInt().coerceAtLeast(360) else 780
    }
    val displayMetricsSnapshot = remember(
        systemDensityDpi,
        smallestScreenWidthDp,
        appThemeSettings.appUiScalePreset,
        appThemeSettings.appFontSizePreset,
        appThemeSettings.appDpiOverridePercent,
    ) {
        buildDisplayMetricsSnapshot(
            systemDensityDpi = systemDensityDpi,
            smallestScreenWidthDp = smallestScreenWidthDp,
            uiScalePreset = appThemeSettings.appUiScalePreset,
            fontSizePreset = appThemeSettings.appFontSizePreset,
            dpiOverridePercent = appThemeSettings.appDpiOverridePercent.takeIf { it > 0 },
        )
    }
    val effectiveDensity = remember(systemDensity, displayMetricsSnapshot.effectiveDensityMultiplier) {
        systemDensity.withDensityScale(displayMetricsSnapshot.effectiveDensityMultiplier)
    }

    CompositionLocalProvider(LocalPlatformContext provides platformContext) {
        ProvideDesktopViewModelOwner {
            ThemeSwitchSnapshotHost(
                preferredStyle = appThemeSettings.themeSwitchTransitionStyle,
                animationsEnabled = appThemeConfig.uiEntranceAnimationEnabled,
                systemReduceMotion = systemReduceMotion,
            ) {
                PureBiliBiliTheme(
                    uiStyle = appThemeSettings.uiStyle,
                    themeMode = appThemeSettings.themeMode,
                    darkTheme = useDarkTheme,
                    dynamicColor = false,
                    amoledDarkTheme = useAmoledDarkTheme,
                    themeColorIndex = appThemeSettings.themeColorIndex,
                    md3ColorSource = appThemeSettings.md3ColorSource,
                    md3CustomColorHex = appThemeSettings.md3CustomColorHex,
                    themeRoleOverrides = appThemeSettings.themeRoleOverrides,
                    wallpaperPaletteOverrides = appThemeSettings.wallpaperPaletteOverrides,
                    seedPaletteStyle = appThemeSettings.seedPaletteStyle,
                    colorStyle = appThemeSettings.colorStyle,
                    colorSpec = appThemeSettings.colorSpec,
                    colorContrast = appThemeSettings.colorContrast,
                    fontSizePreset = appThemeSettings.appFontSizePreset,
                    appFontWeightPreset = appThemeSettings.appFontWeightPreset,
                    appFontFileName = appThemeSettings.appFontFileName,
                    appIconStyle = appThemeSettings.appIconStyle,
                    appLineIconColor = appThemeSettings.appLineIconColor,
                    appListItemStyle = appThemeSettings.appListItemStyle,
                    liquidGlassEnabled = appThemeConfig.liquidGlassEnabled,
                    themeTransitionEnabled = appThemeConfig.uiEntranceAnimationEnabled,
                ) {
                    ProvideUnifiedBlurIntensity {
                        ProvideAppTextSelectionHost {
                            CompositionLocalProvider(
                                LocalDensity provides effectiveDensity,
                                LocalDisplayMetricsSnapshot provides displayMetricsSnapshot,
                                LocalSystemReduceMotion provides systemReduceMotion,
                                LocalSettingsThemeConfiguration provides appThemeSettings,
                                LocalLiquidGlassRenderConfig provides liquidGlassRenderConfig,
                                LocalHomeCardDynamicTintEnabled provides effectiveHomeSettings.homeCardDynamicTintEnabled,
                                LocalHomeCardFixedBlurEnabled provides effectiveHomeSettings.homeCardFixedBlurEnabled,
                                LocalHomeCardFrostedGlassEnabled provides effectiveHomeSettings.homeCardFrostedGlassEnabled,
                                LocalUiSkinState provides uiSkinState,
                                LocalHomeWallpaperSelection provides homeWallpaperSelection,
                                LocalGlobalWallpaperUri provides globalWallpaperUri,
                                LocalGlobalWallpaperBackdropVisible provides globalWallpaperVisible,
                                LocalMainHazeState provides mainHazeState,
                                LocalWallpaperHazeState provides null,
                                LocalSubReplyPreviewLikesEnabled provides commentDisplaySettings.subReplyPreviewLikesEnabled,
                                LocalCommentIpLocationEnabled provides commentDisplaySettings.commentIpLocationEnabled,
                                LocalCommentSexEnabled provides commentDisplaySettings.commentSexEnabled,
                                LocalDetailedCommentTimeEnabled provides commentDisplaySettings.detailedCommentTimeEnabled,
                                LocalCommentReplyPreviewVisible provides commentDisplaySettings.commentReplyPreviewVisible,
                                LocalCommentHideSearchKeywords provides commentDisplaySettings.commentHideSearchKeywords,
                                content = content,
                            )
                        }
                    }
                }
            }
        }
    }
}
