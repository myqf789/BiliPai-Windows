package com.android.purebilibili.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.android.purebilibili.core.network.policy.GithubMirrorSettings
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.plugin.sdk.DesktopPluginPlatformContext
import com.android.purebilibili.plugin.sdk.PluginPlatformContext

fun main(args: Array<String>) {
    val storageConfig = PortableDataPaths.loadOrInitialize()
    val logger = DesktopLogging.initialize(storageConfig.logsDir)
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

    application {
        val windowState = rememberWindowState(width = 1120.dp, height = 720.dp)
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "BiliPai (Windows 10 KMP Skeleton)",
        ) {
            BiliPaiDesktopSkeletonApp(
                storageConfig = storageConfig,
                runtimePolicy = runtimePolicy,
            )
        }
    }
}

@Composable
private fun BiliPaiDesktopSkeletonApp(
    storageConfig: PortableStorageConfig,
    runtimePolicy: Win10RuntimePolicy,
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "BiliPai Windows 10 KMP Desktop",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Portable data root: ${storageConfig.rootDir}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Config file: ${storageConfig.configFile}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Image cache: ${storageConfig.imageCacheDir} (48 MB memory cap)",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "OS policy: ${runtimePolicy.osName} ${runtimePolicy.osVersion} | Win11 Mica: ${runtimePolicy.enableWin11MicaBackdrop}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
