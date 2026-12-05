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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.network.policy.GithubMirrorSettings
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.theme.PureBiliBiliTheme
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
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.android.purebilibili.plugin.sdk.DesktopPluginPlatformContext
import com.android.purebilibili.plugin.sdk.PluginPlatformContext
import java.awt.Dimension
import java.awt.Frame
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
    CoreFeatureRuntime.isDebugBuild = false
    SharedFeatureInit.ensureWired()
    TokenManager.init(AppRuntimeContext.require())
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
        val useDarkTheme = when (appThemeSettings.themeMode) {
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
            AppThemeMode.FOLLOW_SYSTEM -> true
        }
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
        LaunchedEffect(uiState.isFullscreen) {
            windowState.placement = if (uiState.isFullscreen) {
                WindowPlacement.Fullscreen
            } else {
                WindowPlacement.Floating
            }
        }

        Window(
            onCloseRequest = {
                trayController.close()
                controller.close()
                exitApplication()
            },
            visible = mainWindowVisible,
            state = windowState,
            title = "BiliPai (Windows 10 KMP Desktop)",
            undecorated = true,
            resizable = true,
        ) {
            LaunchedEffect(window, runtimePolicy.buildInfo) {
                window.minimumSize = Dimension(640, 480)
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
                useDarkTheme = useDarkTheme,
            ) {
                Surface {
                    DesktopShellScreen(
                        controller = controller,
                        powerController = powerController,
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
                            windowState.placement = if (fullscreen) {
                                WindowPlacement.Fullscreen
                            } else {
                                WindowPlacement.Floating
                            }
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
                useDarkTheme = useDarkTheme,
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
private fun DesktopAppTheme(
    platformContext: PlatformContext,
    appThemeSettings: AppThemeSettings,
    useDarkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPlatformContext provides platformContext) {
        ProvideDesktopViewModelOwner {
            PureBiliBiliTheme(
            uiStyle = appThemeSettings.uiStyle,
            themeMode = appThemeSettings.themeMode,
            darkTheme = useDarkTheme,
            dynamicColor = false,
            amoledDarkTheme = appThemeSettings.darkThemeStyle == DarkThemeStyle.AMOLED,
            themeColorIndex = appThemeSettings.themeColorIndex,
            md3ColorSource = if (appThemeSettings.md3ColorSource == Md3ColorSource.FOLLOW_WALLPAPER) {
                Md3ColorSource.CUSTOM
            } else {
                appThemeSettings.md3ColorSource
            },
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
            liquidGlassEnabled = false,
            themeTransitionEnabled = false,
            content = content,
        )
        }
    }
}
