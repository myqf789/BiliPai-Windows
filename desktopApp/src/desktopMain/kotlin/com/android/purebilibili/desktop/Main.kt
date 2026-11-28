package com.android.purebilibili.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.network.policy.GithubMirrorSettings
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.desktop.player.DesktopPlayerHostScreen
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.player.DesktopPlayerSmokeRunner
import com.android.purebilibili.plugin.sdk.DesktopPluginPlatformContext
import com.android.purebilibili.plugin.sdk.PluginPlatformContext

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
    val runtimePolicy = Win10Compatibility.resolveRuntimePolicy()
    DesktopCoilConfig.configure(storageConfig.imageCacheDir)

    val pluginContext: PluginPlatformContext = DesktopPluginPlatformContext
    val mirrorDefaults = GithubMirrorSettings()
    val speedOptionsCount = DEFAULT_PLAYBACK_SPEED_OPTIONS.size

    logger.info(
        "BiliPai Desktop bootstrap: os=${runtimePolicy.osName} ${runtimePolicy.osVersion} (${runtimePolicy.osArch}), " +
            "micaEnabled=${runtimePolicy.enableWin11MicaBackdrop}, " +
            "dataDir=${storageConfig.rootDir}, " +
            "coilMemLimitMb=${DesktopCoilConfig.DEFAULT_MEMORY_CACHE_MAX_BYTES / (1024 * 1024)}, " +
            "pluginCtx=${pluginContext::class.simpleName}, " +
            "mirrorSource=${mirrorDefaults.source}, speedOptions=$speedOptionsCount"
    )
    println("BiliPai portable data root: ${storageConfig.rootDir}")
    println("BiliPai portable config file: ${storageConfig.configFile}")

    if ("--headless-check" in args) {
        return
    }

    if ("--smoke-player" in args) {
        DesktopPlayerSmokeRunner.run(storageConfig)
        return
    }

    application {
        val controller = remember {
            DesktopPlayerSessionController.createDefault(
                headless = false,
                storageConfig = storageConfig,
            )
        }
        DisposableEffect(controller) {
            onDispose { controller.close() }
        }

        val uiState by controller.uiState.collectAsState()
        val windowState = rememberWindowState(width = 1280.dp, height = 780.dp)
        LaunchedEffect(uiState.isFullscreen) {
            windowState.placement = if (uiState.isFullscreen) {
                WindowPlacement.Fullscreen
            } else {
                WindowPlacement.Floating
            }
        }

        Window(
            onCloseRequest = {
                controller.close()
                exitApplication()
            },
            state = windowState,
            title = "BiliPai (Windows 10 KMP Desktop Player)",
        ) {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface {
                    DesktopPlayerHostScreen(
                        controller = controller,
                        onRequestFullscreenToggle = { fullscreen ->
                            windowState.placement = if (fullscreen) {
                                WindowPlacement.Fullscreen
                            } else {
                                WindowPlacement.Floating
                            }
                        },
                    )
                }
            }
        }
    }
}
