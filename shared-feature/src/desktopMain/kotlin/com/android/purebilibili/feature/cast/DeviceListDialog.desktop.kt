package com.android.purebilibili.feature.cast

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.util.LogCollector
import com.android.purebilibili.plugin.sdk.DesktopPluginPlatformContext
import com.android.purebilibili.plugin.sdk.PluginPlatformContext

internal actual fun PlatformContext.toPluginPlatformContext(): PluginPlatformContext = DesktopPluginPlatformContext

internal actual fun PluginPlatformContext.toPlatformContext(): PlatformContext = AppRuntimeContext.require()

@Composable
internal actual fun rememberLocalNetworkPermissionRequester(
    onResult: () -> Unit,
): () -> Unit = onResult

internal actual fun openPlatformAppNetworkSettings(context: PlatformContext) = Unit

internal actual fun exportCastDiagnosticLog(context: PlatformContext) {
    LogCollector.exportAndShare(context)
}
